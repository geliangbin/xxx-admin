package com.nexloko.lkl.module.hotel.service.iot.ota;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.iot.ota.vo.IotOtaFirmwarePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.ota.vo.IotOtaFirmwareRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.ota.vo.IotOtaFirmwareSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.version.vo.VersionSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicemodel.DeviceModelDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotProductDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.version.VersionDO;
import com.nexloko.lkl.module.hotel.dal.mysql.devicemodel.DeviceModelMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotProductMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.version.VersionMapper;
import com.nexloko.lkl.module.hotel.enums.version.VersionFileTypeEnum;
import com.nexloko.lkl.module.hotel.service.version.VersionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_MANAGE_PRODUCT_NOT_FOUND;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.VERSION_NOT_EXISTS;

/**
 * OTA 固件兼容服务。
 *
 * <p>重要：/iot/ota/firmware/* 不再维护第二份 h_self_iot_firmware，统一读写 version 表。
 * 因此“版本管理”页面、OTA 固件页、网关升级、门锁升级看到的是同一份固件 URL。</p>
 */
@Service
public class IotOtaFirmwareCompatService {

    @Resource private VersionMapper versionMapper;
    @Resource private VersionService versionService;
    @Resource private IotProductMapper productMapper;
    @Resource private DeviceModelMapper modelMapper;

    public PageResult<IotOtaFirmwareRespVO> getPage(IotOtaFirmwarePageReqVO reqVO) {
        PageResult<VersionDO> page = versionMapper.selectPage(
                reqVO,
                new LambdaQueryWrapperX<VersionDO>()
                        .eq(VersionDO::getFileType, VersionFileTypeEnum.PRODUCT_FIRMWARE.getType())
                        .likeIfPresent(VersionDO::getAlias, reqVO.getName())
                        .eqIfPresent(VersionDO::getProductId, reqVO.getProductId())
                        .betweenIfPresent(VersionDO::getCreateTime, reqVO.getCreateTime())
                        .orderByDesc(VersionDO::getId)
        );
        List<IotOtaFirmwareRespVO> list = page.getList().stream().map(this::toResp).collect(Collectors.toList());
        return new PageResult<>(list, page.getTotal());
    }

    public IotOtaFirmwareRespVO get(Long id) {
        return toResp(checkFirmware(id));
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(IotOtaFirmwareSaveReqVO reqVO) {
        if (reqVO.getProductId() == null) throw new IllegalArgumentException("产品不能为空");
        if (StrUtil.isBlank(reqVO.getVersion())) throw new IllegalArgumentException("版本号不能为空");
        if (StrUtil.isBlank(reqVO.getFileUrl())) throw new IllegalArgumentException("固件文件不能为空");

        IotProductDO product = checkProduct(reqVO.getProductId());
        VersionSaveReqVO save = buildSaveReq(reqVO, product, null);
        return versionService.createVersion(save);
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(IotOtaFirmwareSaveReqVO reqVO) {
        VersionDO old = checkFirmware(reqVO.getId());
        Long productId = reqVO.getProductId() != null ? reqVO.getProductId() : old.getProductId();
        IotProductDO product = checkProduct(productId);
        VersionSaveReqVO save = buildSaveReq(reqVO, product, old);
        save.setId(old.getId());
        versionService.updateVersion(save);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        versionService.deleteVersion(id);
    }

    private VersionSaveReqVO buildSaveReq(IotOtaFirmwareSaveReqVO reqVO, IotProductDO product, VersionDO old) {
        DeviceModelDO model = product.getModelId() == null ? null : modelMapper.selectById(product.getModelId());
        if (model == null || product.getCategoryId() == null) {
            throw new IllegalArgumentException("产品没有绑定有效的产品分类/硬件型号，不能创建OTA固件");
        }

        VersionSaveReqVO save = new VersionSaveReqVO();
        save.setFileType(VersionFileTypeEnum.PRODUCT_FIRMWARE.getType());
        save.setCategoryId(product.getCategoryId());
        save.setProductId(product.getId());
        save.setModelId(model.getId());
        save.setAlias(StrUtil.blankToDefault(StrUtil.trim(reqVO.getName()), old == null ? product.getProductName() : old.getAlias()));
        save.setProtocol(model.getProtocolVersion());
        save.setDeviceModel(model.getHardwareVersion());
        save.setVersion(StrUtil.blankToDefault(StrUtil.trim(reqVO.getVersion()), old == null ? null : old.getVersion()));
        save.setUrl(StrUtil.blankToDefault(StrUtil.trim(reqVO.getFileUrl()), old == null ? null : old.getUrl()));
        save.setOtaVersionCode(reqVO.getOtaVersionCode() != null ? reqVO.getOtaVersionCode() : old == null ? null : old.getOtaVersionCode());
        save.setFileSizeBytes(reqVO.getFileSize() != null ? reqVO.getFileSize() : old == null ? null : old.getFileSizeBytes());
        save.setFileMd5(resolveMd5(reqVO, old));
        save.setOriginal(old == null ? null : old.getOriginal());
        save.setUpgradeMode("gateway");
        save.setRemark(StrUtil.blankToDefault(StrUtil.trim(reqVO.getDescription()), old == null ? null : old.getRemark()));
        save.setStatus(old == null || old.getStatus() == null ? 1 : old.getStatus());
        return save;
    }

    private VersionDO checkFirmware(Long id) {
        VersionDO firmware = id == null ? null : versionMapper.selectById(id);
        if (firmware == null || !Objects.equals(firmware.getFileType(), VersionFileTypeEnum.PRODUCT_FIRMWARE.getType())) {
            throw exception(VERSION_NOT_EXISTS);
        }
        return firmware;
    }

    private IotProductDO checkProduct(Long productId) {
        IotProductDO product = productId == null ? null : productMapper.selectById(productId);
        if (product == null || Boolean.TRUE.equals(product.getDeleted()) || Integer.valueOf(0).equals(product.getStatus())) {
            throw exception(IOT_MANAGE_PRODUCT_NOT_FOUND);
        }
        return product;
    }

    private IotOtaFirmwareRespVO toResp(VersionDO firmware) {
        IotOtaFirmwareRespVO resp = new IotOtaFirmwareRespVO();
        resp.setId(firmware.getId());
        resp.setName(firmware.getAlias());
        resp.setDescription(firmware.getRemark());
        resp.setVersion(firmware.getVersion());
        resp.setProductId(firmware.getProductId());
        resp.setProductName(firmware.getProductName());
        resp.setFileUrl(firmware.getUrl());
        resp.setOtaVersionCode(firmware.getOtaVersionCode());
        resp.setFileSize(firmware.getFileSizeBytes());
        resp.setFileDigestAlgorithm(StrUtil.isBlank(firmware.getFileMd5()) ? null : "MD5");
        resp.setFileDigestValue(firmware.getFileMd5());
        resp.setCreateTime(firmware.getCreateTime());
        return resp;
    }

    private String resolveMd5(IotOtaFirmwareSaveReqVO reqVO, VersionDO old) {
        if (StrUtil.isBlank(reqVO.getFileDigestValue())) return old == null ? null : old.getFileMd5();
        if (StrUtil.isBlank(reqVO.getFileDigestAlgorithm())
                || Objects.equals("MD5", reqVO.getFileDigestAlgorithm().trim().toUpperCase())) {
            return reqVO.getFileDigestValue().trim();
        }
        return old == null ? null : old.getFileMd5();
    }
}
