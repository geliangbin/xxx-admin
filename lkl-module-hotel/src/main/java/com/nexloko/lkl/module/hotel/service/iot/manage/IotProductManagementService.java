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
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotProductCategoryDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotProductDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.devicemodel.DeviceModelMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotProductCategoryMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotProductMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_DEVICE_MODEL_NOT_FOUND;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_MANAGE_PRODUCT_KEY_USED;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_MANAGE_PRODUCT_MODEL_USED;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_MANAGE_PRODUCT_NOT_FOUND;

/**
 * IoT 产品管理 Service
 *
 * 负责 IoT 产品的分页查询、详情查询、创建、修改、
 * 状态管理及删除等业务处理。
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

    /**
     * 分页查询 IoT 产品
     */
    public PageResult<IotProductRespVO> getPage(IotProductPageReqVO reqVO) {
        PageResult<IotProductDO> page = productMapper.selectPage(
                reqVO,
                new LambdaQueryWrapperX<IotProductDO>()
                        .likeIfPresent(IotProductDO::getProductName, reqVO.getName())
                        .likeIfPresent(IotProductDO::getProductKey, reqVO.getProductKey())
                        .eqIfPresent(IotProductDO::getCategoryId, reqVO.getCategoryId())
                        .eqIfPresent(IotProductDO::getModelId, reqVO.getModelId())
                        .eqIfPresent(IotProductDO::getConnectType, reqVO.getDeviceType())
                        .eqIfPresent(IotProductDO::getStatus, reqVO.getStatus())
                        .eq(IotProductDO::getDeleted, false)
                        .orderByDesc(IotProductDO::getId)
        );

        return new PageResult<>(
                page.getList()
                        .stream()
                        .map(this::toResp)
                        .collect(Collectors.toList()),
                page.getTotal()
        );
    }

    /**
     * 获取产品详情
     */
    public IotProductRespVO get(Long id) {
        return toResp(check(id));
    }

    /**
     * 根据 ProductKey 获取产品
     */
    public IotProductRespVO getByKey(String productKey) {
        IotProductDO product = productMapper.selectByProductKey(productKey);

        if (product == null) {
            throw exception(IOT_MANAGE_PRODUCT_NOT_FOUND);
        }

        return toResp(product);
    }

    /**
     * 获取启用的产品简单列表
     *
     * @param connectType 连接类型
     */
    public List<IotProductRespVO> getSimpleList(Integer connectType) {
        return productMapper.selectEnabledList(connectType)
                .stream()
                .map(this::toResp)
                .collect(Collectors.toList());
    }

    /**
     * 创建 IoT 产品
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(IotProductSaveReqVO reqVO) {
        DeviceModelDO model = checkModel(reqVO.getModelId());

        // 一个硬件型号只允许绑定一个 IoT 产品
        IotProductDO existsModel = productMapper.selectByModelId(model.getId());

        if (existsModel != null) {
            throw exception(IOT_MANAGE_PRODUCT_MODEL_USED);
        }

        // ProductKey 未填写时自动生成
        String productKey = StrUtil.blankToDefault(
                StrUtil.trim(reqVO.getProductKey()),
                IdUtil.fastSimpleUUID().substring(0, 16)
        );

        if (productMapper.selectByProductKey(productKey) != null) {
            throw exception(IOT_MANAGE_PRODUCT_KEY_USED);
        }

        IotProductDO product = new IotProductDO();

        fill(
                product,
                reqVO,
                model,
                productKey
        );

        productMapper.insert(product);

        return product.getId();
    }

    /**
     * 更新 IoT 产品
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(IotProductSaveReqVO reqVO) {
        IotProductDO product = check(reqVO.getId());
        DeviceModelDO model = checkModel(reqVO.getModelId());

        // 校验硬件型号是否已被其他产品使用
        IotProductDO modelProduct =
                productMapper.selectByModelId(model.getId());

        if (modelProduct != null
                && !Objects.equals(
                modelProduct.getId(),
                product.getId()
        )) {
            throw exception(IOT_MANAGE_PRODUCT_MODEL_USED);
        }

        String productKey = StrUtil.blankToDefault(
                StrUtil.trim(reqVO.getProductKey()),
                product.getProductKey()
        );

        // 校验 ProductKey 是否已被其他产品使用
        IotProductDO keyProduct =
                productMapper.selectByProductKey(productKey);

        if (keyProduct != null
                && !Objects.equals(
                keyProduct.getId(),
                product.getId()
        )) {
            throw exception(IOT_MANAGE_PRODUCT_KEY_USED);
        }

        fill(
                product,
                reqVO,
                model,
                productKey
        );

        productMapper.updateById(product);
    }

    /**
     * 更新产品状态
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, Integer status) {
        IotProductDO product = check(id);

        product.setStatus(
                status == null
                        ? 0
                        : status
        );

        productMapper.updateById(product);
    }

    /**
     * 删除产品
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        productMapper.deleteById(check(id));
    }

    /**
     * 填充产品数据
     */
    private void fill(
            IotProductDO product,
            IotProductSaveReqVO reqVO,
            DeviceModelDO model,
            String productKey) {

        product.setModelId(model.getId());
        product.setProductName(reqVO.getName().trim());
        product.setDeviceType(model.getDeviceType());

        product.setConnectType(connectType(model));

        product.setCategoryId(reqVO.getCategoryId());
        product.setProductKey(productKey);

        product.setRegisterEnabled(
                Boolean.FALSE.equals(reqVO.getRegisterEnabled())
                        ? 0
                        : 1
        );

        product.setProtocolId(reqVO.getProtocolId());
        product.setNetType(reqVO.getNetType());

        product.setProtocolType(
                StrUtil.blankToDefault(
                        reqVO.getProtocolType(),
                        "emqx"
                )
        );

        product.setSerializeType(
                StrUtil.blankToDefault(
                        reqVO.getSerializeType(),
                        "binary"
                )
        );

        product.setIcon(reqVO.getIcon());
        product.setPicUrl(reqVO.getPicUrl());
        product.setDescription(reqVO.getDescription());

        // MQTT 默认配置
        product.setMqttEnabled(1);

        product.setMqttVersion(
                product.getMqttVersion() == null
                        ? 5
                        : product.getMqttVersion()
        );

        product.setDefaultQos(
                product.getDefaultQos() == null
                        ? 1
                        : product.getDefaultQos()
        );

        product.setDefaultKeepalive(
                product.getDefaultKeepalive() == null
                        ? 60
                        : product.getDefaultKeepalive()
        );

        product.setCleanSession(
                product.getCleanSession() == null
                        ? 0
                        : product.getCleanSession()
        );

        product.setAuthAlgorithm(
                StrUtil.blankToDefault(
                        product.getAuthAlgorithm(),
                        "SHA256"
                )
        );

        product.setSaltPosition(
                StrUtil.blankToDefault(
                        product.getSaltPosition(),
                        "suffix"
                )
        );

        product.setSecretVersion(
                product.getSecretVersion() == null
                        ? 1
                        : product.getSecretVersion()
        );

        product.setTopicTemplate(
                StrUtil.blankToDefault(
                        product.getTopicTemplate(),
                        "sys/${productKey}/${deviceMac}/thing/#"
                )
        );

        product.setStatus(
                reqVO.getStatus() == null
                        ? 1
                        : reqVO.getStatus()
        );
    }

    /**
     * 根据硬件型号的设备层级计算产品连接类型。
     *
     * deviceLevel = 1 -> 网关设备
     * deviceLevel = 2 -> 网关子设备
     * 其他             -> 普通设备
     */
    private int connectType(DeviceModelDO model) {
        if (model.getDeviceLevel() != null
                && model.getDeviceLevel() == 1) {
            return 2;
        }

        if (model.getDeviceLevel() != null
                && model.getDeviceLevel() == 2) {
            return 1;
        }

        return 0;
    }

    /**
     * 校验产品是否存在
     */
    private IotProductDO check(Long id) {
        IotProductDO product = id == null
                ? null
                : productMapper.selectById(id);

        if (product == null
                || Boolean.TRUE.equals(product.getDeleted())) {
            throw exception(IOT_MANAGE_PRODUCT_NOT_FOUND);
        }

        return product;
    }

    /**
     * 校验硬件型号是否存在且可用
     */
    private DeviceModelDO checkModel(Long id) {
        DeviceModelDO model = id == null
                ? null
                : modelMapper.selectById(id);

        if (model == null
                || Boolean.TRUE.equals(model.getDeleted())
                || Integer.valueOf(0).equals(model.getStatus())) {
            throw exception(IOT_DEVICE_MODEL_NOT_FOUND);
        }

        return model;
    }

    /**
     * 产品 DO 转响应 VO
     */
    private IotProductRespVO toResp(IotProductDO product) {
        IotProductRespVO respVO = new IotProductRespVO();

        respVO.setId(product.getId());
        respVO.setName(product.getProductName());
        respVO.setModelId(product.getModelId());
        respVO.setBusinessDeviceType(product.getDeviceType());

        respVO.setProductKey(product.getProductKey());

        respVO.setRegisterEnabled(
                !Integer.valueOf(0)
                        .equals(product.getRegisterEnabled())
        );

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

        // =========================
        // 硬件型号信息
        // =========================

        DeviceModelDO model = product.getModelId() == null
                ? null
                : modelMapper.selectById(product.getModelId());

        if (model != null) {
            respVO.setModelName(
                    model.getProductName()
                            + " / P"
                            + model.getProtocolVersion()
                            + "-H"
                            + model.getHardwareVersion()
            );
        }

        // =========================
        // 产品分类信息
        // =========================

        IotProductCategoryDO category =
                product.getCategoryId() == null
                        ? null
                        : categoryMapper.selectById(
                        product.getCategoryId()
                );

        if (category != null
                && !Boolean.TRUE.equals(category.getDeleted())) {
            respVO.setCategoryName(category.getName());
        }

        // =========================
        // 产品设备数量
        // =========================

        Long deviceCount = deviceMapper.selectCount(
                new LambdaQueryWrapper<DeviceDO>()
                        .eq(
                                DeviceDO::getModelId,
                                product.getModelId()
                        )
                        .eq(
                                DeviceDO::getDeleted,
                                false
                        )
        );

        respVO.setDeviceCount(
                deviceCount == null
                        ? 0
                        : deviceCount
        );

        return respVO;
    }

}
