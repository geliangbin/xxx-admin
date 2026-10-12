package com.nexloko.lkl.module.hotel.service.version;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.version.vo.VersionHardwareMatchRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.version.vo.VersionPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.version.vo.VersionProductOptionRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.version.vo.VersionSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicemodel.DeviceModelDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotProductCategoryDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotProductDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.version.VersionDO;
import com.nexloko.lkl.module.hotel.dal.mysql.devicemodel.DeviceModelMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotProductCategoryMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotProductMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.version.VersionMapper;
import com.nexloko.lkl.module.hotel.enums.version.VersionFileTypeEnum;
import com.nexloko.lkl.module.infra.store.StorageService;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 产品统一固件/版本仓库 Service。
 *
 * <p>OTA 专用入口继续按分类/产品/型号主数据严格校验；普通版本管理允许协议版本独立填写，
 * 但硬件型号必须命中 h_device_model，并由后端回填产品/型号快照，防止前端伪造产品归属。</p>
 */
@Service
@Validated
public class VersionServiceImpl implements VersionService {

    @Resource private VersionMapper versionMapper;
    @Resource private IotProductMapper productMapper;
    @Resource private IotProductCategoryMapper categoryMapper;
    @Resource private DeviceModelMapper modelMapper;
    @Resource private Environment environment;
    @Resource private StorageService storageService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createVersion(VersionSaveReqVO reqVO) {
        normalizeSaveReqVO(reqVO, null);

        VersionDO version;
        String gatewaySlot;
        if (hasProductContext(reqVO)) {
            // OTA 专用入口：保留原有产品/型号主数据严格校验。
            ProductContext context = resolveProductContext(reqVO);
            gatewaySlot = resolveGatewayFirmwareSlot(context.model.getDeviceType(), context.product.getProductName());
            if (gatewaySlot == null) {
                validateVersionUnique(reqVO, context);
            }
            switchReleaseVersion(reqVO.getId(), context.hardwareVersion, reqVO.getReleaseType());
            applyGatewayFirmwareStableUrl(reqVO, context.model.getDeviceType(), context.product.getProductName());
            version = BeanUtils.toBean(reqVO, VersionDO.class);
            fillContext(version, context);
        } else {
            // 版本管理：协议可变，但硬件型号必须先在 h_device_model 中匹配到唯一产品。
            HardwareContext context = resolveHardwareContext(reqVO.getDeviceModel());
            reqVO.setDeviceModel(context.hardwareVersion);
            gatewaySlot = resolveGatewayFirmwareSlot(context.deviceType, context.productName);
            if (gatewaySlot == null) {
                validateLegacyVersionUnique(reqVO);
            }
            switchReleaseVersion(reqVO.getId(), context.hardwareVersion, reqVO.getReleaseType());
            applyGatewayFirmwareStableUrl(reqVO, context.deviceType, context.productName);
            version = BeanUtils.toBean(reqVO, VersionDO.class);
            fillHardwareContext(version, context);
        }

        // 仅 WiFi 网关继续使用固定 MinIO 对象，因此数据库采用“固定槽位单记录”模型。
        // 蓝牙网关已经回归普通版本管理：允许普通文件类型、普通 URL、普通存储路径，并按常规版本记录新增。
        if (gatewaySlot != null) {
            return upsertSpecialGatewayVersion(version, gatewaySlot);
        }

        versionMapper.insert(version);
        return version.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateVersion(VersionSaveReqVO reqVO) {
        if (reqVO.getId() == null) {
            throw exception(VERSION_ID_REQUIRED);
        }
        VersionDO oldVersion = validateVersionExists(reqVO.getId());
        normalizeSaveReqVO(reqVO, oldVersion);

        VersionDO updateObj;
        String gatewaySlot;
        if (hasProductContext(reqVO)) {
            ProductContext context = resolveProductContext(reqVO);
            gatewaySlot = resolveGatewayFirmwareSlot(context.model.getDeviceType(), context.product.getProductName());
            if (gatewaySlot == null) {
                validateVersionUnique(reqVO, context);
            }
            switchReleaseVersion(reqVO.getId(), context.hardwareVersion, reqVO.getReleaseType());
            applyGatewayFirmwareStableUrl(reqVO, context.model.getDeviceType(), context.product.getProductName());
            updateObj = BeanUtils.toBean(reqVO, VersionDO.class);
            fillContext(updateObj, context);
        } else {
            HardwareContext context = resolveHardwareContext(reqVO.getDeviceModel());
            reqVO.setDeviceModel(context.hardwareVersion);
            gatewaySlot = resolveGatewayFirmwareSlot(context.deviceType, context.productName);
            if (gatewaySlot == null) {
                validateLegacyVersionUnique(reqVO);
            }
            switchReleaseVersion(reqVO.getId(), context.hardwareVersion, reqVO.getReleaseType());
            applyGatewayFirmwareStableUrl(reqVO, context.deviceType, context.productName);
            updateObj = BeanUtils.toBean(reqVO, VersionDO.class);
            fillHardwareContext(updateObj, context);
        }

        versionMapper.updateById(updateObj);
        if (gatewaySlot != null) {
            deleteOtherSpecialGatewayVersions(gatewaySlot, updateObj.getId());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteVersion(Long id) {
        if (id == null) throw exception(VERSION_ID_REQUIRED);
        VersionDO version = validateVersionExists(id);
        String gatewaySlot = resolveGatewayFirmwareSlot(version.getDeviceType(), version.getProductName());
        if (gatewaySlot != null) {
            // 特殊网关是“槽位记录”，删除任一历史重复行时一并清空该槽位的全部未删除记录。
            deleteSpecialGatewayVersions(gatewaySlot);
            return;
        }
        versionMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteVersionListByIds(List<Long> ids) {
        if (CollUtil.isEmpty(ids)) throw exception(VERSION_IDS_REQUIRED);
        List<Long> normalIds = new ArrayList<>();
        List<String> gatewaySlots = new ArrayList<>();
        for (Long id : ids) {
            VersionDO version = validateVersionExists(id);
            String slot = resolveGatewayFirmwareSlot(version.getDeviceType(), version.getProductName());
            if (slot == null) {
                normalIds.add(id);
            } else if (!gatewaySlots.contains(slot)) {
                gatewaySlots.add(slot);
            }
        }
        if (!normalIds.isEmpty()) {
            versionMapper.deleteByIds(normalIds);
        }
        for (String slot : gatewaySlots) {
            deleteSpecialGatewayVersions(slot);
        }
    }

    @Override
    public VersionDO getVersion(Long id) {
        return versionMapper.selectById(id);
    }

    @Override
    public PageResult<VersionDO> getVersionPage(VersionPageReqVO pageReqVO) {
        normalizePageReq(pageReqVO);
        return versionMapper.selectPage(pageReqVO);
    }

    @Override
    public List<VersionDO> getEnabledVersionListByDeviceModel(String deviceModel) {
        String hardwareVersion = normalizeVersion(deviceModel);
        if (StrUtil.isBlank(hardwareVersion)) {
            return java.util.Collections.emptyList();
        }
        if (isProdRuntime()) {
            // 生产环境设备侧只暴露最终 release，避免误刷 test。
            VersionDO release = versionMapper.selectLatestReleaseByDeviceModel(hardwareVersion);
            return release == null ? java.util.Collections.emptyList() : java.util.Collections.singletonList(release);
        }

        // 开发/测试/预发布环境允许同时存在多个 test 版本，只返回 test，绝不返回 release。
        List<VersionDO> result = new ArrayList<>();
        for (VersionDO version : versionMapper.selectEnabledListByDeviceModel(hardwareVersion)) {
            if ("test".equalsIgnoreCase(StrUtil.blankToDefault(version.getReleaseType(), ""))) {
                result.add(version);
            }
        }
        return result;
    }


    @Override
    public VersionHardwareMatchRespVO matchHardwareModel(String deviceModel) {
        String hardwareVersion = normalizeVersion(deviceModel);
        List<DeviceModelDO> models = modelMapper.selectEnabledListByHardwareVersion(hardwareVersion);
        VersionHardwareMatchRespVO resp = new VersionHardwareMatchRespVO();
        resp.setHardwareVersion(hardwareVersion);

        if (CollUtil.isEmpty(models)) {
            resp.setMatched(false);
            resp.setMessage("硬件型号 " + hardwareVersion + " 未在 h_device_model 中匹配到启用型号");
            return resp;
        }
        if (isHardwareProductAmbiguous(models)) {
            resp.setMatched(false);
            resp.setMessage("硬件型号 " + hardwareVersion + " 匹配到多个不同产品，请先整理 h_device_model 主数据");
            return resp;
        }

        HardwareContext context = buildHardwareContext(hardwareVersion, models);
        if (StrUtil.isBlank(context.productName)) {
            resp.setMatched(false);
            resp.setMessage("硬件型号 " + hardwareVersion + " 未配置产品名称，不能创建版本");
            return resp;
        }

        resp.setMatched(true);
        resp.setModelId(context.model.getId());
        resp.setProductName(context.productName);
        resp.setDeviceType(context.deviceType);
        resp.setGatewayFirmwareSlot(resolveGatewayFirmwareSlot(context.deviceType, context.productName));
        return resp;
    }

    @Override
    public List<VersionProductOptionRespVO> getProductOptions() {
        List<IotProductDO> products = productMapper.selectList(new LambdaQueryWrapper<IotProductDO>()
                .eq(IotProductDO::getDeleted, false)
                .eq(IotProductDO::getStatus, 1)
                .orderByAsc(IotProductDO::getCategoryId)
                .orderByAsc(IotProductDO::getProductName));
        List<VersionProductOptionRespVO> result = new ArrayList<>();
        for (IotProductDO product : products) {
            if (product.getModelId() == null || product.getCategoryId() == null) continue;
            DeviceModelDO model = modelMapper.selectById(product.getModelId());
            IotProductCategoryDO category = categoryMapper.selectById(product.getCategoryId());
            if (!isActiveModel(model) || !isActiveCategory(category)) continue;

            VersionProductOptionRespVO option = new VersionProductOptionRespVO();
            option.setCategoryId(category.getId());
            option.setCategoryName(category.getName());
            option.setProductId(product.getId());
            option.setProductName(product.getProductName());
            option.setProductKey(product.getProductKey());
            option.setModelId(model.getId());
            option.setModelProductName(model.getProductName());
            option.setDeviceType(model.getDeviceType());
            option.setConnectType(product.getConnectType());
            option.setProtocolVersion(normalizeVersion(model.getProtocolVersion()));
            option.setHardwareVersion(normalizeVersion(model.getHardwareVersion()));
            result.add(option);
        }
        result.sort(Comparator.comparing(VersionProductOptionRespVO::getCategoryName, Comparator.nullsLast(String::compareTo))
                .thenComparing(VersionProductOptionRespVO::getProductName, Comparator.nullsLast(String::compareTo))
                .thenComparing(VersionProductOptionRespVO::getProtocolVersion, Comparator.nullsLast(String::compareTo))
                .thenComparing(VersionProductOptionRespVO::getHardwareVersion, Comparator.nullsLast(String::compareTo)));
        return result;
    }

    /**
     * OTA 专用入口会完整携带 categoryId/productId/modelId，继续走严格产品主数据校验。
     * 普通版本管理不传这三个字段，只按输入的硬件型号到 h_device_model 反查产品。
     */
    private boolean hasProductContext(VersionSaveReqVO reqVO) {
        boolean hasAny = reqVO.getCategoryId() != null || reqVO.getProductId() != null || reqVO.getModelId() != null;
        boolean hasAll = reqVO.getCategoryId() != null && reqVO.getProductId() != null && reqVO.getModelId() != null;
        if (hasAny && !hasAll) {
            throw new IllegalArgumentException("产品分类、产品、硬件型号必须同时传入，或全部不传");
        }
        return hasAll;
    }

    private ProductContext resolveProductContext(VersionSaveReqVO reqVO) {
        IotProductCategoryDO category = reqVO.getCategoryId() == null ? null : categoryMapper.selectById(reqVO.getCategoryId());
        if (!isActiveCategory(category)) {
            throw exception(VERSION_CATEGORY_INVALID);
        }

        IotProductDO product = reqVO.getProductId() == null ? null : productMapper.selectById(reqVO.getProductId());
        if (product == null || Boolean.TRUE.equals(product.getDeleted()) || Integer.valueOf(0).equals(product.getStatus())) {
            throw exception(VERSION_PRODUCT_INVALID);
        }
        if (!ObjUtil.equal(product.getCategoryId(), category.getId())) {
            throw exception(VERSION_PRODUCT_CATEGORY_NOT_MATCH);
        }

        DeviceModelDO model = reqVO.getModelId() == null ? null : modelMapper.selectById(reqVO.getModelId());
        if (!isActiveModel(model)) {
            throw exception(VERSION_MODEL_INVALID);
        }
        if (!ObjUtil.equal(product.getModelId(), model.getId())) {
            throw exception(VERSION_PRODUCT_MODEL_NOT_MATCH);
        }
        if (product.getDeviceType() != null && model.getDeviceType() != null
                && !ObjUtil.equal(product.getDeviceType(), model.getDeviceType())) {
            throw exception(VERSION_PRODUCT_MODEL_NOT_MATCH);
        }

        ProductContext context = new ProductContext();
        context.category = category;
        context.product = product;
        context.model = model;
        context.protocol = normalizeVersion(model.getProtocolVersion());
        context.hardwareVersion = normalizeVersion(model.getHardwareVersion());
        return context;
    }

    /**
     * 普通版本管理按硬件型号匹配 h_device_model。协议版本不参与匹配，允许同一硬件型号发布不同协议版本。
     */
    private HardwareContext resolveHardwareContext(String deviceModel) {
        String hardwareVersion = normalizeVersion(deviceModel);
        List<DeviceModelDO> models = modelMapper.selectEnabledListByHardwareVersion(hardwareVersion);
        if (CollUtil.isEmpty(models)) {
            throw exception(VERSION_HARDWARE_MODEL_NOT_FOUND, hardwareVersion);
        }
        if (isHardwareProductAmbiguous(models)) {
            throw exception(VERSION_HARDWARE_MODEL_AMBIGUOUS, hardwareVersion);
        }

        HardwareContext context = buildHardwareContext(hardwareVersion, models);
        if (StrUtil.isBlank(context.productName)) {
            throw exception(VERSION_HARDWARE_MODEL_PRODUCT_EMPTY, hardwareVersion);
        }
        return context;
    }

    private boolean isHardwareProductAmbiguous(List<DeviceModelDO> models) {
        String productName = null;
        Integer deviceType = null;
        boolean first = true;
        for (DeviceModelDO model : models) {
            String currentProductName = trimToNull(model.getProductName());
            if (first) {
                productName = currentProductName;
                deviceType = model.getDeviceType();
                first = false;
            } else if (!ObjUtil.equal(productName, currentProductName) || !ObjUtil.equal(deviceType, model.getDeviceType())) {
                return true;
            }
        }
        return false;
    }

    private HardwareContext buildHardwareContext(String hardwareVersion, List<DeviceModelDO> models) {
        DeviceModelDO selectedModel = models.get(0);
        IotProductDO selectedProduct = null;
        for (DeviceModelDO model : models) {
            IotProductDO product = productMapper.selectByModelId(model.getId());
            if (product != null && !Boolean.TRUE.equals(product.getDeleted()) && !Integer.valueOf(0).equals(product.getStatus())) {
                selectedModel = model;
                selectedProduct = product;
                break;
            }
        }

        HardwareContext context = new HardwareContext();
        context.model = selectedModel;
        context.product = selectedProduct;
        context.hardwareVersion = hardwareVersion;
        // 产品名称以 h_device_model.product_name 为唯一来源；iot_product 仅用于补充关联 ID。
        context.productName = trimToNull(selectedModel.getProductName());
        context.deviceType = selectedModel.getDeviceType();
        if (selectedProduct != null && selectedProduct.getCategoryId() != null) {
            IotProductCategoryDO category = categoryMapper.selectById(selectedProduct.getCategoryId());
            if (isActiveCategory(category)) {
                context.category = category;
            }
        }
        return context;
    }

    private void fillHardwareContext(VersionDO version, HardwareContext context) {
        version.setModelId(context.model.getId());
        version.setDeviceType(context.deviceType);
        version.setProductName(context.productName);
        version.setDeviceModel(context.hardwareVersion);

        if (context.product != null) {
            version.setProductId(context.product.getId());
            version.setCategoryId(context.product.getCategoryId());
        }
        if (context.category != null) {
            version.setCategoryName(StrUtil.trim(context.category.getName()));
        }
    }

    /**
     * 仅 WiFi 网关保留硬件特殊 OTA 通道：版本记录 URL 固定指向 MinIO 稳定对象。
     *
     * <p>蓝牙网关不再进入该分支，行为与其它普通型号一致：</p>
     * <p>1. 不限制为 HTTP 固定地址；</p>
     * <p>2. 不限制只能上传 .bin；</p>
     * <p>3. 不限制固定 MinIO 路径；</p>
     * <p>4. 不采用固定槽位单记录覆盖模型。</p>
     */
    private void applyGatewayFirmwareStableUrl(VersionSaveReqVO reqVO, Integer deviceType, String productName) {
        String slot = resolveGatewayFirmwareSlot(deviceType, productName);
        if (slot == null) {
            return;
        }
        String expectedUrl = storageService.getFixedGatewayFirmwareUrl(slot);
        if (!expectedUrl.equals(reqVO.getUrl())) {
            throw new ServiceException(400, "请先在当前版本表单上传网关 .bin 固件；网关固件只能使用固定下载地址");
        }
        storageService.assertFixedGatewayFirmwareExists(slot);
        reqVO.setUrl(expectedUrl);
        reqVO.setOriginal(storageService.getFixedGatewayFirmwareFileName(slot));
    }

    private String resolveGatewayFirmwareSlot(Integer deviceType, String productName) {
        if (!Integer.valueOf(7).equals(deviceType) || StrUtil.isBlank(productName)) {
            return null;
        }
        String normalized = productName.toLowerCase(Locale.ROOT)
                .replace(" ", "")
                .replace("_", "")
                .replace("-", "");
        // 蓝牙网关不再作为固定固件槽位处理，必须与其它普通型号走相同上传/版本逻辑。
        if (normalized.contains("wifi网关") || normalized.contains("无线网关") || normalized.contains("wifigateway")) {
            return "wifi";
        }
        return null;
    }

    /**
     * WiFi 网关固定 MinIO 对象与 version 表采用同一个“槽位单记录”模型。
     *
     * <p>如果数据库已经存在 WiFi 槽位记录：覆盖最新一条，不再 INSERT；
     * 同时逻辑删除其余历史重复行。蓝牙网关不进入此逻辑。</p>
     */
    private Long upsertSpecialGatewayVersion(VersionDO version, String slot) {
        List<VersionDO> existing = selectSpecialGatewayVersions(slot);
        if (CollUtil.isEmpty(existing)) {
            versionMapper.insert(version);
            return version.getId();
        }

        // 保留当前最新记录 ID，避免部署补丁后第一次保存时突然回退到很早的历史 ID。
        VersionDO canonical = existing.stream()
                .max(Comparator.comparing(VersionDO::getId, Comparator.nullsLast(Long::compareTo)))
                .orElse(existing.get(0));
        version.setId(canonical.getId());
        versionMapper.updateById(version);
        deleteOtherSpecialGatewayVersions(slot, canonical.getId());
        return canonical.getId();
    }

    /** 查询某个固定固件槽位的全部未删除记录，包含启用和禁用历史行。 */
    private List<VersionDO> selectSpecialGatewayVersions(String slot) {
        if (StrUtil.isBlank(slot)) {
            return java.util.Collections.emptyList();
        }
        List<VersionDO> candidates = versionMapper.selectList(new LambdaQueryWrapper<VersionDO>()
                .eq(VersionDO::getDeviceType, 7)
                .orderByDesc(VersionDO::getId));
        List<VersionDO> result = new ArrayList<>();
        for (VersionDO candidate : candidates) {
            if (slot.equals(resolveGatewayFirmwareSlot(candidate.getDeviceType(), candidate.getProductName()))) {
                result.add(candidate);
            }
        }
        return result;
    }

    /** 删除同一固定槽位除 canonicalId 之外的所有历史重复记录。 */
    private void deleteOtherSpecialGatewayVersions(String slot, Long canonicalId) {
        List<Long> duplicateIds = new ArrayList<>();
        for (VersionDO candidate : selectSpecialGatewayVersions(slot)) {
            if (canonicalId == null || !ObjUtil.equal(canonicalId, candidate.getId())) {
                duplicateIds.add(candidate.getId());
            }
        }
        if (!duplicateIds.isEmpty()) {
            versionMapper.deleteByIds(duplicateIds);
        }
    }

    /** 删除一个固定固件槽位对应的全部未删除 version 记录。 */
    private void deleteSpecialGatewayVersions(String slot) {
        List<Long> ids = new ArrayList<>();
        for (VersionDO candidate : selectSpecialGatewayVersions(slot)) {
            ids.add(candidate.getId());
        }
        if (!ids.isEmpty()) {
            versionMapper.deleteByIds(ids);
        }
    }

    /**
     * 切换同一硬件型号的唯一正式版本。
     *
     * <p>当当前版本被设置为 release 时：
     * 1. 先锁定该硬件型号对应的 h_device_model 行，串行化同型号发布操作；
     * 2. 自动把其它 release 版本统一改为 test；
     * 3. 调用方随后在同一事务内新增/更新当前版本为 release。
     *
     * 这样前端只需要选择当前版本为 release，不需要先手工把旧正式版本改成 test。</p>
     */
    private void switchReleaseVersion(Long currentId, String hardwareVersion, String releaseType) {
        if (!"release".equals(releaseType)) {
            return;
        }

        // FOR UPDATE 锁必须位于 create/update 的事务内，保证同一硬件型号的 release 切换串行执行。
        List<Long> lockedModelIds = modelMapper.selectIdsByHardwareVersionForUpdate(hardwareVersion);
        if (CollUtil.isEmpty(lockedModelIds)) {
            throw exception(VERSION_HARDWARE_MODEL_NOT_FOUND, hardwareVersion);
        }

        versionMapper.demoteOtherReleaseVersions(hardwareVersion, currentId);
    }

    private boolean isActiveCategory(IotProductCategoryDO category) {
        return category != null && !Boolean.TRUE.equals(category.getDeleted()) && !Integer.valueOf(0).equals(category.getStatus());
    }

    private boolean isActiveModel(DeviceModelDO model) {
        return model != null && !Boolean.TRUE.equals(model.getDeleted()) && !Integer.valueOf(0).equals(model.getStatus());
    }

    private void fillContext(VersionDO version, ProductContext context) {
        version.setCategoryId(context.category.getId());
        version.setCategoryName(StrUtil.trim(context.category.getName()));
        version.setProductId(context.product.getId());
        version.setProductName(StrUtil.trim(context.product.getProductName()));
        version.setModelId(context.model.getId());
        version.setDeviceType(context.model.getDeviceType());
        version.setProtocol(context.protocol);
        version.setDeviceModel(context.hardwareVersion);
    }

    private void validateVersionUnique(VersionSaveReqVO reqVO, ProductContext context) {
        VersionDO dbVersion = versionMapper.selectByUniqueCondition(
                reqVO.getFileType(), context.category.getId(), context.product.getId(), context.model.getId(),
                context.protocol, context.hardwareVersion, reqVO.getVersion());
        if (dbVersion == null) return;
        if (reqVO.getId() == null || !ObjUtil.equal(dbVersion.getId(), reqVO.getId())) {
            throw exception(VERSION_DUPLICATE);
        }
    }

    private void validateLegacyVersionUnique(VersionSaveReqVO reqVO) {
        VersionDO dbVersion = versionMapper.selectByLegacyUniqueCondition(
                reqVO.getFileType(), reqVO.getDeviceModel(), reqVO.getProtocol(), reqVO.getVersion());
        if (dbVersion == null) return;
        if (reqVO.getId() == null || !ObjUtil.equal(dbVersion.getId(), reqVO.getId())) {
            throw exception(VERSION_DUPLICATE);
        }
    }

    private VersionDO validateVersionExists(Long id) {
        VersionDO version = versionMapper.selectById(id);
        if (version == null) throw exception(VERSION_NOT_EXISTS);
        return version;
    }

    /**
     * 保持版本下载 URL 稳定：修改时即使重新上传文件，也沿用旧 version.url。
     * 这样历史 OTA 任务、审计数据及后续下载引用不会因为后台编辑而失效。
     */
    private void normalizeSaveReqVO(VersionSaveReqVO reqVO, VersionDO oldVersion) {
        if (reqVO.getFileType() == null) reqVO.setFileType(VersionFileTypeEnum.DEFAULT_TYPE);
        reqVO.setAlias(trimToNull(reqVO.getAlias()));
        reqVO.setProtocol(normalizeVersion(reqVO.getProtocol()));
        reqVO.setDeviceModel(normalizeVersion(reqVO.getDeviceModel()));
        reqVO.setVersion(trimToNull(reqVO.getVersion()));
        reqVO.setReleaseType(normalizeReleaseType(reqVO.getReleaseType(), oldVersion));
        validateReleaseTypeForEnvironment(reqVO.getReleaseType());
        reqVO.setFileSize(trimToNull(reqVO.getFileSize()));
        reqVO.setFileMd5(normalizeMd5(reqVO.getFileMd5()));
        reqVO.setUrl(trimToNull(reqVO.getUrl()));
        reqVO.setOriginal(trimToNull(reqVO.getOriginal()));
        reqVO.setUpgradeMode(StrUtil.blankToDefault(trimToNull(reqVO.getUpgradeMode()), "gateway"));
        reqVO.setRemark(trimToNull(reqVO.getRemark()));

        if (oldVersion != null) {
            // 普通版本修改默认仍沿用原 URL，由上传组件覆盖同一对象。
            // 但历史蓝牙网关可能已经被旧逻辑写成固定
            // firmware/gateway/bluetooth/gateway_bluetooth.bin。
            // 这类记录必须允许提交新的普通上传 URL，才能真正退出固定 HTTP/路径/.bin 限制。
            boolean migrateLegacyBluetoothFixedUrl = isLegacyBluetoothFixedVersion(oldVersion);
            if (!migrateLegacyBluetoothFixedUrl
                    && StrUtil.isNotBlank(oldVersion.getUrl())
                    && !isFixedGatewayUploadUrl(reqVO.getUrl())) {
                reqVO.setUrl(oldVersion.getUrl());
            }
            if (StrUtil.isBlank(reqVO.getOriginal())) reqVO.setOriginal(oldVersion.getOriginal());
            if (StrUtil.isBlank(reqVO.getFileSize())) reqVO.setFileSize(oldVersion.getFileSize());
            if (reqVO.getFileSizeBytes() == null) reqVO.setFileSizeBytes(oldVersion.getFileSizeBytes());
            if (StrUtil.isBlank(reqVO.getFileMd5())) reqVO.setFileMd5(oldVersion.getFileMd5());
        }

        if (StrUtil.isBlank(reqVO.getOriginal()) && StrUtil.isNotBlank(reqVO.getUrl())) {
            reqVO.setOriginal(extractFileNameFromUrl(reqVO.getUrl()));
        }
        if (StrUtil.isBlank(reqVO.getFileSize()) && reqVO.getFileSizeBytes() != null) {
            reqVO.setFileSize(formatFileSize(reqVO.getFileSizeBytes()));
        }
        if (reqVO.getStatus() == null) reqVO.setStatus(1);
    }

    private boolean isFixedGatewayUploadUrl(String url) {
        if (StrUtil.isBlank(url)) return false;
        // 当前只有 WiFi 网关仍属于固定固件上传。
        return url.equals(storageService.getFixedGatewayFirmwareUrl("wifi"));
    }

    /**
     * 判断是否为需要从旧“蓝牙固定固件槽位”迁出的历史记录。
     *
     * <p>旧版本曾把蓝牙网关（硬件型号 0x51）固定到
     * firmware/gateway/bluetooth/gateway_bluetooth.bin。
     * 新逻辑不再对蓝牙网关做任何固定 URL/扩展名/目录限制，因此修改这类历史记录时
     * 必须允许 version.url 从旧固定地址切换为普通上传返回的新地址。</p>
     */
    private boolean isLegacyBluetoothFixedVersion(VersionDO version) {
        if (version == null || !Integer.valueOf(7).equals(version.getDeviceType())) {
            return false;
        }

        String productName = StrUtil.blankToDefault(version.getProductName(), "")
                .toLowerCase(Locale.ROOT)
                .replace(" ", "")
                .replace("_", "")
                .replace("-", "");
        boolean bluetoothGateway = productName.contains("蓝牙网关")
                || productName.contains("bluetoothgateway")
                || productName.contains("blegateway")
                || "51".equals(normalizeVersion(version.getDeviceModel()));
        if (!bluetoothGateway) {
            return false;
        }

        String url = StrUtil.blankToDefault(version.getUrl(), "")
                .trim()
                .toLowerCase(Locale.ROOT)
                .replace('\\', '/');
        return url.contains("/firmware/gateway/bluetooth/gateway_bluetooth.bin");
    }

    private void normalizePageReq(VersionPageReqVO reqVO) {
        reqVO.setProtocol(normalizeVersion(reqVO.getProtocol()));
        reqVO.setDeviceModel(normalizeVersion(reqVO.getDeviceModel()));
        reqVO.setVersion(trimToNull(reqVO.getVersion()));
        reqVO.setReleaseType(normalizeReleaseTypeFilter(reqVO.getReleaseType()));
        reqVO.setAlias(trimToNull(reqVO.getAlias()));
        reqVO.setProductName(trimToNull(reqVO.getProductName()));
    }

    private String normalizeVersion(String value) {
        if (StrUtil.isBlank(value)) return null;
        String v = StrUtil.trim(value);
        if (v.startsWith("0x") || v.startsWith("0X")) v = v.substring(2);
        return v.toUpperCase(Locale.ROOT);
    }

    private String normalizeReleaseType(String value, VersionDO oldVersion) {
        String releaseType = trimToNull(value);
        if (releaseType != null) {
            return releaseType.toLowerCase(Locale.ROOT);
        }
        if (oldVersion != null) {
            String oldReleaseType = trimToNull(oldVersion.getReleaseType());
            if (oldReleaseType != null) {
                // 兼容其它入口更新版本时未显式传 releaseType：保留原标记。
                return oldReleaseType.toLowerCase(Locale.ROOT);
            }
        }
        // 未显式传标记时按运行环境给默认值：prod=release，其它环境=test。
        // 这样开发/测试环境即使旧调用方漏传 releaseType，也不会意外创建正式版本。
        return isProdRuntime() ? "release" : "test";
    }

    private void validateReleaseTypeForEnvironment(String releaseType) {
        if ("release".equalsIgnoreCase(releaseType) && !isProdRuntime()) {
            throw new IllegalArgumentException("当前不是 prod 生产环境，禁止创建或修改为 release 正式版本；请使用 test 版本");
        }
    }

    private boolean isProdRuntime() {
        if (environment == null) return false;
        for (String profile : environment.getActiveProfiles()) {
            if ("prod".equalsIgnoreCase(profile)) {
                return true;
            }
        }
        return false;
    }

    private String normalizeReleaseTypeFilter(String value) {
        String releaseType = trimToNull(value);
        return releaseType == null ? null : releaseType.toLowerCase(Locale.ROOT);
    }

    private String normalizeMd5(String value) {
        return StrUtil.isBlank(value) ? null : StrUtil.trim(value).toUpperCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        return StrUtil.isBlank(value) ? null : StrUtil.trim(value);
    }

    private String extractFileNameFromUrl(String url) {
        if (StrUtil.isBlank(url)) return null;
        String cleanUrl = url;
        int queryIndex = cleanUrl.indexOf('?');
        if (queryIndex >= 0) cleanUrl = cleanUrl.substring(0, queryIndex);
        int slashIndex = cleanUrl.lastIndexOf('/');
        return slashIndex >= 0 && slashIndex + 1 < cleanUrl.length() ? cleanUrl.substring(slashIndex + 1) : cleanUrl;
    }

    private String formatFileSize(long bytes) {
        if (bytes < 1024) return bytes + "B";
        if (bytes < 1024L * 1024L) return String.format(Locale.ROOT, "%.2fKB", bytes / 1024D);
        return String.format(Locale.ROOT, "%.2fMB", bytes / 1024D / 1024D);
    }

    private static class HardwareContext {
        private DeviceModelDO model;
        private IotProductDO product;
        private IotProductCategoryDO category;
        private String productName;
        private Integer deviceType;
        private String hardwareVersion;
    }

    private static class ProductContext {
        private IotProductCategoryDO category;
        private IotProductDO product;
        private DeviceModelDO model;
        private String protocol;
        private String hardwareVersion;
    }
    @Override
    public String getLatestReleaseVersionByDeviceModel(String deviceModel) {
        VersionDO version = versionMapper.selectLatestReleaseByDeviceModel(normalizeVersion(deviceModel));
        return version != null ? version.getVersion() : null;
    }
}
