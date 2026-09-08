package com.nexloko.lkl.module.hotel.service.iot.manage;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotProductPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotProductRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotProductSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicemodel.DeviceModelDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceAuthDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotProductCategoryDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotProductDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.version.VersionDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.devicemodel.DeviceModelMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceAuthMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotProductCategoryMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotProductMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.version.VersionMapper;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception0;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.*;

/**
 * IoT 产品管理 Service。
 *
 * <p>产品管理是 iot_product 与 h_device_model 的唯一业务维护入口。页面创建产品时不再先选择
 * h_device_model，而是由本服务在同一事务内自动创建/修改/删除产品对应的型号主数据。</p>
 *
 * <pre>
 * iot_product.category_id -> iot_product_category.id
 * iot_product.model_id    -> h_device_model.id
 * </pre>
 */
@Service
public class IotProductManagementService {

    @Resource
    private IotProductMapper productMapper;
    @Resource
    private IotProductCategoryMapper categoryMapper;
    @Resource
    private DeviceModelMapper modelMapper;
    @Resource
    private DeviceMapper deviceMapper;
    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;
    @Resource
    private VersionMapper versionMapper;
    @Resource
    private IotDeviceAuthMapper deviceAuthMapper;

    /** 分页查询 IoT 产品。主表永远是 iot_product，型号字段按 model_id 关联 h_device_model 回显。 */
    public PageResult<IotProductRespVO> getPage(IotProductPageReqVO reqVO) {
        PageResult<IotProductDO> page = productMapper.selectPage(
                reqVO,
                new LambdaQueryWrapperX<IotProductDO>()
                        .likeIfPresent(IotProductDO::getProductName, reqVO.getName())
                        .likeIfPresent(IotProductDO::getProductKey, reqVO.getProductKey())
                        .eqIfPresent(IotProductDO::getCategoryId, reqVO.getCategoryId())
                        .eqIfPresent(IotProductDO::getModelId, reqVO.getModelId())
                        .eqIfPresent(IotProductDO::getDeviceType, reqVO.getDeviceType())
                        .eqIfPresent(IotProductDO::getStatus, reqVO.getStatus())
                        .eq(IotProductDO::getDeleted, false)
                        .orderByDesc(IotProductDO::getId)
        );

        return new PageResult<>(
                page.getList().stream().map(this::toResp).collect(Collectors.toList()),
                page.getTotal()
        );
    }

    public IotProductRespVO get(Long id) {
        return toResp(check(id));
    }

    public IotProductRespVO getByKey(String productKey) {
        IotProductDO product = productMapper.selectByProductKey(productKey);
        if (product == null) {
            throw exception(IOT_MANAGE_PRODUCT_NOT_FOUND);
        }
        return toResp(product);
    }

    /** 获取启用产品简单列表；connectType 参数为兼容现有接口保留。 */
    public List<IotProductRespVO> getSimpleList(Integer connectType) {
        return productMapper.selectEnabledList(connectType)
                .stream()
                .map(this::toResp)
                .collect(Collectors.toList());
    }

    /**
     * 创建产品：先写 h_device_model，再写 iot_product。任一步失败都会整体回滚。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(IotProductSaveReqVO reqVO) {
        checkCategory(reqVO.getCategoryId());

        String productName = normalizeName(reqVO.getProductName());
        String protocolVersion = normalizeVersion(reqVO.getProtocolVersion());
        String hardwareVersion = normalizeVersion(reqVO.getHardwareVersion());
        Integer deviceType = validateDeviceType(reqVO.getDeviceType());
        Integer status = reqVO.getStatus() == null ? 1 : reqVO.getStatus();

        // 版本管理当前按 hardware_version 单字段匹配产品，因此硬件版本必须在有效主数据中保持唯一。
        validateHardwareVersionUnique(hardwareVersion, null);

        String productKey = StrUtil.blankToDefault(
                StrUtil.trim(reqVO.getProductKey()),
                IdUtil.fastSimpleUUID().substring(0, 16)
        );
        if (productMapper.selectByProductKey(productKey) != null) {
            throw exception(IOT_MANAGE_PRODUCT_KEY_USED);
        }

        DeviceModelDO model = new DeviceModelDO();
        fillModel(model, productName, deviceType, protocolVersion, hardwareVersion, status);
        modelMapper.insert(model);

        IotProductDO product = new IotProductDO();
        fillCore(product, model, reqVO.getCategoryId(), productKey, status);
        fillCreateDefaults(product);
        productMapper.insert(product);
        return product.getId();
    }

    /**
     * 修改产品：同步修改 iot_product 与其 model_id 对应的 h_device_model。
     *
     * <p>ProductKey 始终不可修改。设备类型/协议版本/硬件版本属于硬件身份字段；
     * 一旦已有设备、房间绑定、固件版本或 MQTT 三元组引用，就禁止修改这些身份字段，避免历史数据失配。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(IotProductSaveReqVO reqVO) {
        IotProductDO product = check(reqVO.getId());

        if (StrUtil.isNotBlank(reqVO.getProductKey())
                && !Objects.equals(product.getProductKey(), StrUtil.trim(reqVO.getProductKey()))) {
            throw exception(IOT_MANAGE_PRODUCT_KEY_CHANGE_FORBIDDEN);
        }

        DeviceModelDO model = checkExistingModel(product.getModelId());
        checkCategory(reqVO.getCategoryId());

        String productName = normalizeName(reqVO.getProductName());
        String protocolVersion = normalizeVersion(reqVO.getProtocolVersion());
        String hardwareVersion = normalizeVersion(reqVO.getHardwareVersion());
        Integer deviceType = validateDeviceType(reqVO.getDeviceType());
        Integer status = reqVO.getStatus() == null ? product.getStatus() : reqVO.getStatus();

        boolean identityChanged = !Objects.equals(model.getDeviceType(), deviceType)
                || !Objects.equals(normalizeVersion(model.getProtocolVersion()), protocolVersion)
                || !Objects.equals(normalizeVersion(model.getHardwareVersion()), hardwareVersion);
        if (identityChanged) {
            validateIdentityChangeAllowed(product, model);
            validateHardwareVersionUnique(hardwareVersion, model.getId());
        }

        fillModel(model, productName, deviceType, protocolVersion, hardwareVersion, status);
        modelMapper.updateById(model);

        fillCore(product, model, reqVO.getCategoryId(), product.getProductKey(), status);
        productMapper.updateById(product);
    }

    /** 产品状态与型号状态必须保持一致。 */
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, Integer status) {
        IotProductDO product = check(id);
        int targetStatus = Integer.valueOf(1).equals(status) ? 1 : 0;
        product.setStatus(targetStatus);
        productMapper.updateById(product);

        DeviceModelDO model = checkExistingModel(product.getModelId());
        model.setStatus(targetStatus);
        modelMapper.updateById(model);
    }

    /**
     * 删除产品：必须确认没有运行期引用，然后在同一事务内逻辑删除 iot_product 与 h_device_model。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        IotProductDO product = check(id);
        DeviceModelDO model = checkExistingModel(product.getModelId());
        validateDeleteAllowed(product, model);

        // 先解除产品对型号的有效引用，再删除型号；两步处于同一事务中。
        productMapper.deleteById(product);
        modelMapper.deleteById(model);
    }

    private void validateIdentityChangeAllowed(IotProductDO product, DeviceModelDO model) {
        long deviceCount = countDevices(model.getId());
        long bindCount = countActiveBinds(model.getId());
        long versionCount = countVersions(product.getId(), model.getId());
        long authCount = countAuth(product.getId(), product.getProductKey());
        if (deviceCount + bindCount + versionCount + authCount > 0) {
            throw exception0(IOT_MANAGE_PRODUCT_IDENTITY_IN_USE.getCode(),
                    "产品已被业务数据引用，不能修改设备类型/协议版本/硬件版本。设备={}，有效绑定={}，固件版本={}，MQTT三元组={}",
                    deviceCount, bindCount, versionCount, authCount);
        }
    }

    private void validateDeleteAllowed(IotProductDO product, DeviceModelDO model) {
        long deviceCount = countDevices(model.getId());
        if (deviceCount > 0) {
            throw exception(IOT_MANAGE_PRODUCT_DEVICE_USED, deviceCount);
        }

        long bindCount = countActiveBinds(model.getId());
        if (bindCount > 0) {
            throw exception(IOT_MANAGE_PRODUCT_BIND_USED, bindCount);
        }

        long versionCount = countVersions(product.getId(), model.getId());
        if (versionCount > 0) {
            throw exception(IOT_MANAGE_PRODUCT_VERSION_USED, versionCount);
        }

        long authCount = countAuth(product.getId(), product.getProductKey());
        if (authCount > 0) {
            throw exception(IOT_MANAGE_PRODUCT_AUTH_USED, authCount);
        }
    }

    private long countDevices(Long modelId) {
        if (modelId == null) return 0L;
        Long count = deviceMapper.selectCount(new LambdaQueryWrapper<DeviceDO>()
                .eq(DeviceDO::getModelId, modelId)
                .eq(DeviceDO::getDeleted, false));
        return count == null ? 0L : count;
    }

    private long countActiveBinds(Long modelId) {
        if (modelId == null) return 0L;
        Long count = roomDeviceBindMapper.selectCount(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getModelId, modelId)
                .eq(RoomDeviceBindDO::getDeleted, false));
        return count == null ? 0L : count;
    }

    private long countVersions(Long productId, Long modelId) {
        Long count = versionMapper.selectCount(new LambdaQueryWrapper<VersionDO>()
                .and(w -> w.eq(productId != null, VersionDO::getProductId, productId)
                        .or()
                        .eq(modelId != null, VersionDO::getModelId, modelId))
                .eq(VersionDO::getDeleted, false));
        return count == null ? 0L : count;
    }

    private long countAuth(Long productId, String productKey) {
        Long count = deviceAuthMapper.selectCount(new LambdaQueryWrapper<IotDeviceAuthDO>()
                .and(w -> w.eq(productId != null, IotDeviceAuthDO::getProductRefId, productId)
                        .or()
                        .eq(StrUtil.isNotBlank(productKey), IotDeviceAuthDO::getProductKey, productKey))
                .eq(IotDeviceAuthDO::getDeleted, false));
        return count == null ? 0L : count;
    }

    /** 硬件版本必须唯一；版本管理按该字段反查产品，不能出现一号多产品。 */
    private void validateHardwareVersionUnique(String hardwareVersion, Long excludeModelId) {
        List<DeviceModelDO> models = modelMapper.selectList(new LambdaQueryWrapper<DeviceModelDO>()
                .eq(DeviceModelDO::getHardwareVersion, hardwareVersion)
                .eq(DeviceModelDO::getDeleted, false)
                .ne(excludeModelId != null, DeviceModelDO::getId, excludeModelId));
        if (models != null && !models.isEmpty()) {
            DeviceModelDO exists = models.get(0);
            throw exception0(IOT_MANAGE_PRODUCT_MODEL_USED.getCode(),
                    "硬件版本 {} 已被产品型号占用：{} / P{}-H{}，请勿重复创建",
                    hardwareVersion,
                    StrUtil.blankToDefault(exists.getProductName(), "未命名产品"),
                    StrUtil.blankToDefault(exists.getProtocolVersion(), "-"),
                    StrUtil.blankToDefault(exists.getHardwareVersion(), "-"));
        }
    }

    /**
     * 产品页面只选择业务设备类型；设备层级和父子关系由后端固定规则生成，前端不能伪造。
     * 取电开关(deviceType=4)属于子设备，不属于网关类型。
     */
    private void fillModel(DeviceModelDO model,
                           String productName,
                           Integer deviceType,
                           String protocolVersion,
                           String hardwareVersion,
                           Integer status) {
        model.setProductName(productName);
        model.setDeviceType(deviceType);
        model.setProtocolVersion(protocolVersion);
        model.setHardwareVersion(hardwareVersion);
        model.setStatus(status == null ? 1 : status);

        if (Integer.valueOf(7).equals(deviceType)) {
            model.setDeviceLevel(1);
            model.setParentRequired(0);
            model.setParentDeviceType(null);
            model.setRoomBindable(1);
            model.setControlChannelDefault("SELF_GATEWAY");
        } else if (Integer.valueOf(6).equals(deviceType)) {
            model.setDeviceLevel(3);
            model.setParentRequired(0);
            model.setParentDeviceType(null);
            model.setRoomBindable(0);
            model.setControlChannelDefault("MANUAL");
        } else {
            model.setDeviceLevel(2);
            model.setParentRequired(1);
            model.setParentDeviceType(7);
            model.setRoomBindable(1);
            model.setControlChannelDefault("SELF_GATEWAY");
        }
    }

    private Integer validateDeviceType(Integer deviceType) {
        DeviceTypeEnum type = DeviceTypeEnum.ofType(deviceType);
        if (type == DeviceTypeEnum.UNKNOWN) {
            throw exception(IOT_MANAGE_PRODUCT_DEVICE_TYPE_INVALID);
        }
        return deviceType;
    }

    private String normalizeName(String value) {
        String result = StrUtil.trim(value);
        if (StrUtil.isBlank(result)) {
            throw exception(IOT_MANAGE_PRODUCT_NAME_EMPTY);
        }
        return result;
    }

    private String normalizeVersion(String value) {
        if (value == null) return null;
        return value.trim().replace("0x", "").replace("0X", "").toUpperCase(Locale.ROOT);
    }

    private void fillCore(IotProductDO product,
                          DeviceModelDO model,
                          Long categoryId,
                          String productKey,
                          Integer status) {
        product.setModelId(model.getId());
        product.setProductName(model.getProductName());
        product.setDeviceType(model.getDeviceType());
        product.setConnectType(connectType(model));
        product.setCategoryId(categoryId);
        product.setProductKey(productKey);
        product.setStatus(status == null ? 1 : status);
    }

    private void fillCreateDefaults(IotProductDO product) {
        product.setRegisterEnabled(1);
        product.setProtocolType("emqx");
        product.setSerializeType("binary");
        product.setMqttEnabled(1);
        product.setMqttVersion(5);
        product.setDefaultQos(1);
        product.setDefaultKeepalive(60);
        product.setCleanSession(0);
        product.setAuthAlgorithm("SHA256");
        product.setSaltPosition("suffix");
        product.setSecretVersion(1);
        product.setTopicTemplate("sys/${productKey}/${deviceMac}/thing/#");
    }

    private int connectType(DeviceModelDO model) {
        if (Integer.valueOf(1).equals(model.getDeviceLevel())) {
            return 2;
        }
        if (Integer.valueOf(2).equals(model.getDeviceLevel())) {
            return 1;
        }
        return 0;
    }

    private IotProductDO check(Long id) {
        IotProductDO product = id == null ? null : productMapper.selectById(id);
        if (product == null || Boolean.TRUE.equals(product.getDeleted())) {
            throw exception(IOT_MANAGE_PRODUCT_NOT_FOUND);
        }
        return product;
    }

    private DeviceModelDO checkExistingModel(Long id) {
        DeviceModelDO model = id == null ? null : modelMapper.selectById(id);
        if (model == null || Boolean.TRUE.equals(model.getDeleted())) {
            throw exception(IOT_DEVICE_MODEL_NOT_FOUND);
        }
        return model;
    }

    private IotProductCategoryDO checkCategory(Long id) {
        IotProductCategoryDO category = id == null ? null : categoryMapper.selectById(id);
        if (category == null || Boolean.TRUE.equals(category.getDeleted())) {
            throw exception(IOT_MANAGE_PRODUCT_CATEGORY_NOT_FOUND);
        }
        return category;
    }

    private IotProductRespVO toResp(IotProductDO product) {
        IotProductRespVO respVO = new IotProductRespVO();
        respVO.setId(product.getId());
        respVO.setName(product.getProductName());
        respVO.setModelId(product.getModelId());
        respVO.setBusinessDeviceType(product.getDeviceType());
        respVO.setProductKey(product.getProductKey());
        respVO.setRegisterEnabled(!Integer.valueOf(0).equals(product.getRegisterEnabled()));
        respVO.setProtocolId(product.getProtocolId());
        respVO.setCategoryId(product.getCategoryId());
        respVO.setIcon(product.getIcon());
        respVO.setPicUrl(product.getPicUrl());
        respVO.setDescription(product.getDescription());
        respVO.setStatus(product.getStatus());
        respVO.setDeviceType(product.getConnectType());
        respVO.setNetType(product.getNetType());
        respVO.setProtocolType(product.getProtocolType());
        respVO.setSerializeType(product.getSerializeType());
        respVO.setCreateTime(product.getCreateTime());
        respVO.setDeviceCount(0L);

        DeviceModelDO model = product.getModelId() == null ? null : modelMapper.selectById(product.getModelId());
        if (model != null && !Boolean.TRUE.equals(model.getDeleted())) {
            respVO.setName(model.getProductName());
            respVO.setBusinessDeviceType(model.getDeviceType());
            respVO.setProtocolVersion(model.getProtocolVersion());
            respVO.setHardwareVersion(model.getHardwareVersion());
            respVO.setDeviceLevel(model.getDeviceLevel());
            respVO.setModelName(model.getProductName()
                    + " / P" + model.getProtocolVersion()
                    + "-H" + model.getHardwareVersion());
        }

        IotProductCategoryDO category = product.getCategoryId() == null
                ? null : categoryMapper.selectById(product.getCategoryId());
        if (category != null && !Boolean.TRUE.equals(category.getDeleted())) {
            respVO.setCategoryName(category.getName());
        }
        return respVO;
    }
}
