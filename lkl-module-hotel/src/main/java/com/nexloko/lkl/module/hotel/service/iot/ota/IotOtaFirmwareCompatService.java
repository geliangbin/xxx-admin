package com.nexloko.lkl.module.hotel.service.iot.ota;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.iot.ota.vo.IotOtaFirmwarePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.ota.vo.IotOtaFirmwareRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.ota.vo.IotOtaFirmwareSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotProductDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotFirmwareDO;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotProductMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotFirmwareMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.SELF_IOT_FIRMWARE_NOT_EXISTS;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_MANAGE_PRODUCT_NOT_FOUND;

/**
 * OTA 固件兼容服务。
 *
 * <p>项目已经使用 lkl-module-hotel 中的自有 IoT 数据模型，不再依赖商业/独立的
 * lkl-module-iot。该服务把原前端 /iot/ota/firmware/* API 映射到
 * h_self_iot_firmware，从根源上消除 DefaultController 的“lkl-module-iot 已禁用”兜底。</p>
 */
@Service
public class IotOtaFirmwareCompatService {

    @Resource
    private SelfIotFirmwareMapper firmwareMapper;

    @Resource
    private IotProductMapper productMapper;

    public PageResult<IotOtaFirmwareRespVO> getPage(IotOtaFirmwarePageReqVO reqVO) {
        String productName = null;
        if (reqVO.getProductId() != null) {
            productName = checkProduct(reqVO.getProductId()).getProductName();
        }

        PageResult<SelfIotFirmwareDO> page = firmwareMapper.selectPage(
                reqVO,
                new LambdaQueryWrapperX<SelfIotFirmwareDO>()
                        .likeIfPresent(SelfIotFirmwareDO::getFirmwareName, reqVO.getName())
                        .eqIfPresent(SelfIotFirmwareDO::getProductName, productName)
                        .betweenIfPresent(SelfIotFirmwareDO::getCreateTime, reqVO.getCreateTime())
                        .eq(SelfIotFirmwareDO::getDeleted, false)
                        .orderByDesc(SelfIotFirmwareDO::getId)
        );

        List<IotOtaFirmwareRespVO> list = page.getList().stream()
                .map(this::toResp)
                .collect(Collectors.toList());
        return new PageResult<>(list, page.getTotal());
    }

    public IotOtaFirmwareRespVO get(Long id) {
        return toResp(checkFirmware(id));
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(IotOtaFirmwareSaveReqVO reqVO) {
        if (reqVO.getProductId() == null) {
            throw new IllegalArgumentException("产品不能为空");
        }
        if (StrUtil.isBlank(reqVO.getVersion())) {
            throw new IllegalArgumentException("版本号不能为空");
        }
        if (StrUtil.isBlank(reqVO.getFileUrl())) {
            throw new IllegalArgumentException("固件文件不能为空");
        }

        IotProductDO product = checkProduct(reqVO.getProductId());
        SelfIotFirmwareDO firmware = new SelfIotFirmwareDO();
        firmware.setFirmwareName(StrUtil.trim(reqVO.getName()));
        firmware.setProductName(product.getProductName());
        firmware.setDeviceType(product.getDeviceType());
        firmware.setFirmwareVersion(StrUtil.trim(reqVO.getVersion()));
        firmware.setFileUrl(StrUtil.trim(reqVO.getFileUrl()));
        firmware.setFileSize(reqVO.getFileSize());
        firmware.setFileMd5(resolveMd5(reqVO));
        firmware.setUpgradeMode("mqtt");
        // SelfIotFirmwareMapper.selectEnabledById 约定 0 = 启用。
        firmware.setStatus(0);
        firmware.setRemark(StrUtil.trim(reqVO.getDescription()));
        firmware.setDeleted(false);
        firmwareMapper.insert(firmware);
        return firmware.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(IotOtaFirmwareSaveReqVO reqVO) {
        SelfIotFirmwareDO firmware = checkFirmware(reqVO.getId());
        firmware.setFirmwareName(StrUtil.trim(reqVO.getName()));
        firmware.setRemark(StrUtil.trim(reqVO.getDescription()));

        // 当前前端编辑页只允许修改名称、描述；下面保留兼容能力，调用方显式传值时才更新。
        if (reqVO.getProductId() != null) {
            IotProductDO product = checkProduct(reqVO.getProductId());
            firmware.setProductName(product.getProductName());
            firmware.setDeviceType(product.getDeviceType());
        }
        if (StrUtil.isNotBlank(reqVO.getVersion())) {
            firmware.setFirmwareVersion(StrUtil.trim(reqVO.getVersion()));
        }
        if (StrUtil.isNotBlank(reqVO.getFileUrl())) {
            firmware.setFileUrl(StrUtil.trim(reqVO.getFileUrl()));
        }
        if (reqVO.getFileSize() != null) {
            firmware.setFileSize(reqVO.getFileSize());
        }
        String md5 = resolveMd5(reqVO);
        if (StrUtil.isNotBlank(md5)) {
            firmware.setFileMd5(md5);
        }
        firmwareMapper.updateById(firmware);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        checkFirmware(id);
        firmwareMapper.deleteById(id);
    }

    private SelfIotFirmwareDO checkFirmware(Long id) {
        if (id == null) {
            throw exception(SELF_IOT_FIRMWARE_NOT_EXISTS);
        }
        SelfIotFirmwareDO firmware = firmwareMapper.selectOne(
                new LambdaQueryWrapper<SelfIotFirmwareDO>()
                        .eq(SelfIotFirmwareDO::getId, id)
                        .eq(SelfIotFirmwareDO::getDeleted, false)
                        .last("LIMIT 1")
        );
        if (firmware == null) {
            throw exception(SELF_IOT_FIRMWARE_NOT_EXISTS);
        }
        return firmware;
    }

    private IotProductDO checkProduct(Long productId) {
        IotProductDO product = productId == null ? null : productMapper.selectById(productId);
        if (product == null || Boolean.TRUE.equals(product.getDeleted())) {
            throw exception(IOT_MANAGE_PRODUCT_NOT_FOUND);
        }
        return product;
    }

    private IotOtaFirmwareRespVO toResp(SelfIotFirmwareDO firmware) {
        IotOtaFirmwareRespVO resp = new IotOtaFirmwareRespVO();
        resp.setId(firmware.getId());
        resp.setName(firmware.getFirmwareName());
        resp.setDescription(firmware.getRemark());
        resp.setVersion(firmware.getFirmwareVersion());
        resp.setProductName(firmware.getProductName());
        resp.setProductId(resolveProductId(firmware.getProductName(), firmware.getDeviceType()));
        resp.setFileUrl(firmware.getFileUrl());
        resp.setFileSize(firmware.getFileSize());
        resp.setFileDigestAlgorithm(StrUtil.isBlank(firmware.getFileMd5()) ? null : "MD5");
        resp.setFileDigestValue(firmware.getFileMd5());
        resp.setCreateTime(firmware.getCreateTime());
        return resp;
    }

    /**
     * h_self_iot_firmware 历史表没有 product_id 字段，为避免数据库迁移风险，
     * 通过 product_name + device_type 反查当前 iot_product。
     */
    private Long resolveProductId(String productName, Integer deviceType) {
        if (StrUtil.isBlank(productName)) {
            return null;
        }
        IotProductDO product = productMapper.selectOne(
                new LambdaQueryWrapper<IotProductDO>()
                        .eq(IotProductDO::getProductName, productName)
                        .eq(deviceType != null, IotProductDO::getDeviceType, deviceType)
                        .eq(IotProductDO::getDeleted, false)
                        .orderByDesc(IotProductDO::getId)
                        .last("LIMIT 1")
        );
        return product == null ? null : product.getId();
    }

    private String resolveMd5(IotOtaFirmwareSaveReqVO reqVO) {
        if (StrUtil.isBlank(reqVO.getFileDigestValue())) {
            return null;
        }
        if (StrUtil.isBlank(reqVO.getFileDigestAlgorithm())
                || Objects.equals("MD5", reqVO.getFileDigestAlgorithm().trim().toUpperCase())) {
            return reqVO.getFileDigestValue().trim();
        }
        return null;
    }
}
