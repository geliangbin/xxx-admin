package com.nexloko.lkl.module.hotel.service.version;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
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
 * <p>分类、产品、硬件型号三层主数据决定 protocol/deviceModel/deviceType/productName/categoryName，
 * 前端只负责选择 ID，后端负责最终校验和快照，杜绝“手输 20/A2 但实际选了网关型号”的脏数据。</p>
 */
@Service
@Validated
public class VersionServiceImpl implements VersionService {

    /** 业务设备类型：7=网关。 */
    private static final int DEVICE_TYPE_GATEWAY = 7;
    /** IoT 产品连接形态：2=网关设备。 */
    private static final int CONNECT_TYPE_GATEWAY = 2;

    @Resource private VersionMapper versionMapper;
    @Resource private IotProductMapper productMapper;
    @Resource private IotProductCategoryMapper categoryMapper;
    @Resource private DeviceModelMapper modelMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createVersion(VersionSaveReqVO reqVO) {
        normalizeSaveReqVO(reqVO, null);
        ProductContext context = resolveProductContext(reqVO);
        applyOtaVersionCodePolicy(reqVO, context);
        validateVersionUnique(reqVO, context);

        VersionDO version = BeanUtils.toBean(reqVO, VersionDO.class);
        fillContext(version, context);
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
        ProductContext context = resolveProductContext(reqVO);
        applyOtaVersionCodePolicy(reqVO, context);
        validateVersionUnique(reqVO, context);

        VersionDO updateObj = BeanUtils.toBean(reqVO, VersionDO.class);
        fillContext(updateObj, context);
        versionMapper.updateById(updateObj);
    }

    @Override
    public void deleteVersion(Long id) {
        if (id == null) throw exception(VERSION_ID_REQUIRED);
        validateVersionExists(id);
        versionMapper.deleteById(id);
    }

    @Override
    public void deleteVersionListByIds(List<Long> ids) {
        if (CollUtil.isEmpty(ids)) throw exception(VERSION_IDS_REQUIRED);
        for (Long id : ids) validateVersionExists(id);
        versionMapper.deleteByIds(ids);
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
        return versionMapper.selectEnabledListByDeviceModel(normalizeVersion(deviceModel));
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
            option.setOtaVersionCodeRequired(requiresOtaVersionCode(model.getDeviceType(), product.getConnectType()));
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
     * OTA 版本码不是通用固件字段，只服务于当前网关二进制 OTA 协议。
     *
     * <p>当前协议约束为：业务设备类型 7=网关，且产品连接形态 2=网关设备。
     * 门锁、取电、发卡器、门禁/梯禁等产品不使用该 1B 版本码，保存时统一清空，
     * 避免历史脏值让前端误以为这些产品也走 F1/09 网关 OTA。</p>
     */
    private void applyOtaVersionCodePolicy(VersionSaveReqVO reqVO, ProductContext context) {
        if (!requiresOtaVersionCode(context.model.getDeviceType(), context.product.getConnectType())) {
            reqVO.setOtaVersionCode(null);
            return;
        }
        Integer code = reqVO.getOtaVersionCode();
        if (code == null) {
            throw new IllegalArgumentException("当前产品为网关固件，OTA版本码不能为空，请填写0~255的协议版本码");
        }
        if (code < 0 || code > 255) {
            throw new IllegalArgumentException("OTA版本码必须在0~255之间，实际=" + code);
        }
    }

    private boolean requiresOtaVersionCode(Integer deviceType, Integer connectType) {
        return Integer.valueOf(DEVICE_TYPE_GATEWAY).equals(deviceType)
                && Integer.valueOf(CONNECT_TYPE_GATEWAY).equals(connectType);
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
        reqVO.setReleaseType(normalizeReleaseType(reqVO.getReleaseType()));
        reqVO.setFileSize(trimToNull(reqVO.getFileSize()));
        reqVO.setFileMd5(normalizeMd5(reqVO.getFileMd5()));
        reqVO.setUrl(trimToNull(reqVO.getUrl()));
        reqVO.setOriginal(trimToNull(reqVO.getOriginal()));
        reqVO.setUpgradeMode(StrUtil.blankToDefault(trimToNull(reqVO.getUpgradeMode()), "gateway"));
        reqVO.setRemark(trimToNull(reqVO.getRemark()));

        if (oldVersion != null) {
            if (StrUtil.isNotBlank(oldVersion.getUrl())) {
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

    private String normalizeReleaseType(String value) {
        String releaseType = trimToNull(value);
        return releaseType == null ? "release" : releaseType.toLowerCase(Locale.ROOT);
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
