package com.nexloko.lkl.module.hotel.service.iot.debug;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayOtaFirmwareOptionRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.version.VersionDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.version.VersionMapper;
import com.nexloko.lkl.module.hotel.enums.version.VersionFileTypeEnum;
import com.nexloko.lkl.module.hotel.service.selfiot.protocol.GatewayOtaProtocolVersionCodec;
import lombok.AllArgsConstructor;
import lombok.Data;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * MQTT 调试台 F1/09 固件选择与服务端最终解析。
 *
 * <p>设计原则：</p>
 * <ol>
 *   <li>版本号、协议版本、URL 全部从 version 表读取，浏览器提交值不作为可信来源；</li>
 *   <li>网关已入库时按 modelId / deviceType + hardwareVersion 过滤，避免刷错型号；</li>
 *   <li>网关未入库时仅返回启用的网关产品固件，供纯 MQTT 联调选择；</li>
 *   <li>当前工程 F1/09 的 wire content 固定 1B，继续遵循现有协议实现：从 version.protocol 取值；</li>
 *   <li>version.url 用于升级文件来源、审计和网关侧下载，不把 URL 强行拼进 1B F1/09 content。</li>
 * </ol>
 */
@Service
public class GatewayOtaFirmwareDebugService {

    private static final int DEVICE_TYPE_GATEWAY = 7;

    @Resource private DeviceMapper deviceMapper;
    @Resource private VersionMapper versionMapper;

    public List<LklGatewayOtaFirmwareOptionRespVO> listOptions(String gatewayMac) {
        String normalizedMac = normalizeMac(gatewayMac);
        DeviceDO gateway = activeGateway(normalizedMac);
        List<VersionDO> candidates;
        if (gateway != null) {
            candidates = versionMapper.selectGatewayOtaEnabledList(
                    gateway.getModelId(), gateway.getDeviceType(), normalizeVersion(gateway.getHardwareVersion()));
        } else {
            candidates = versionMapper.selectList(new LambdaQueryWrapper<VersionDO>()
                    .eq(VersionDO::getFileType, VersionFileTypeEnum.PRODUCT_FIRMWARE.getType())
                    .eq(VersionDO::getStatus, 1)
                    .eq(VersionDO::getDeviceType, DEVICE_TYPE_GATEWAY)
                    .orderByDesc(VersionDO::getId));
        }
        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }
        List<LklGatewayOtaFirmwareOptionRespVO> result = new ArrayList<>(candidates.size());
        for (VersionDO candidate : candidates) {
            result.add(toOption(candidate, gateway));
        }
        return result;
    }

    /**
     * 下发前最终解析。即使前端已经选择并生成 contentHex，这里仍按 versionId 重新取库并覆盖。
     */
    public ResolvedFirmware resolveForPublish(String gatewayMac, Long versionId) {
        if (versionId == null) {
            throw new IllegalArgumentException("F1/09 请先从版本管理选择目标固件版本");
        }
        String normalizedMac = normalizeMac(gatewayMac);
        DeviceDO gateway = activeGateway(normalizedMac);
        VersionDO firmware = versionMapper.selectEnabledById(versionId);
        if (firmware == null) {
            throw new IllegalArgumentException("F1/09 目标固件不存在、已禁用或不是产品固件: versionId=" + versionId);
        }
        if (firmware.getDeviceType() != null && !Objects.equals(firmware.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            throw new IllegalArgumentException("F1/09 仅允许选择网关固件，当前 version.deviceType=" + firmware.getDeviceType());
        }
        assertCompatible(firmware, gateway);
        if (StrUtil.isBlank(firmware.getVersion())) {
            throw new IllegalArgumentException("目标固件缺少固件版本号: versionId=" + versionId);
        }
        if (StrUtil.isBlank(firmware.getUrl())) {
            throw new IllegalArgumentException("目标固件缺少下载URL: versionId=" + versionId);
        }
        int contentByte = GatewayOtaProtocolVersionCodec.toProtocolByte(firmware.getProtocol());
        String contentHex = String.format("%02X", contentByte & 0xFF);
        return new ResolvedFirmware(firmware, contentHex);
    }

    private LklGatewayOtaFirmwareOptionRespVO toOption(VersionDO firmware, DeviceDO gateway) {
        LklGatewayOtaFirmwareOptionRespVO vo = new LklGatewayOtaFirmwareOptionRespVO();
        vo.setVersionId(firmware.getId());
        vo.setAlias(firmware.getAlias());
        vo.setFirmwareVersion(firmware.getVersion());
        vo.setProtocolVersion(firmware.getProtocol());
        vo.setHardwareVersion(firmware.getDeviceModel());
        vo.setReleaseType(firmware.getReleaseType());
        vo.setFileUrl(firmware.getUrl());
        vo.setFileSizeBytes(firmware.getFileSizeBytes());
        vo.setFileMd5(firmware.getFileMd5());
        try {
            assertCompatible(firmware, gateway);
            if (StrUtil.isBlank(firmware.getVersion())) {
                throw new IllegalArgumentException("缺少固件版本号");
            }
            if (StrUtil.isBlank(firmware.getUrl())) {
                throw new IllegalArgumentException("缺少固件下载URL");
            }
            vo.setContentHex(String.format("%02X",
                    GatewayOtaProtocolVersionCodec.toProtocolByte(firmware.getProtocol()) & 0xFF));
            vo.setSelectable(true);
        } catch (RuntimeException ex) {
            vo.setSelectable(false);
            vo.setUnavailableReason(ex.getMessage());
        }
        return vo;
    }

    private void assertCompatible(VersionDO firmware, DeviceDO gateway) {
        if (gateway == null) {
            return; // 纯联调网关可能尚未进入 h_device；仍然只允许 deviceType=7 的启用产品固件。
        }
        if (gateway.getDeviceType() != null && !Objects.equals(gateway.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            throw new IllegalArgumentException("当前MAC在h_device中不是网关设备: deviceType=" + gateway.getDeviceType());
        }
        if (firmware.getModelId() != null && gateway.getModelId() != null
                && !Objects.equals(firmware.getModelId(), gateway.getModelId())) {
            throw new IllegalArgumentException("固件型号与当前网关modelId不匹配");
        }
        String firmwareHardware = normalizeVersion(firmware.getDeviceModel());
        String gatewayHardware = normalizeVersion(gateway.getHardwareVersion());
        if (StrUtil.isNotBlank(firmwareHardware) && StrUtil.isNotBlank(gatewayHardware)
                && !firmwareHardware.equals(gatewayHardware)) {
            throw new IllegalArgumentException("固件硬件型号与当前网关不匹配: firmware="
                    + firmware.getDeviceModel() + ", gateway=" + gateway.getHardwareVersion());
        }
    }

    private DeviceDO activeGateway(String gatewayMac) {
        DeviceDO device = deviceMapper.selectByDeviceMac(gatewayMac);
        return device != null && !Boolean.TRUE.equals(device.getDeleted()) ? device : null;
    }

    private String normalizeMac(String mac) {
        if (mac == null) {
            throw new IllegalArgumentException("gatewayMac不能为空");
        }
        String value = mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
        if (!value.matches("^[0-9A-F]{12}$")) {
            throw new IllegalArgumentException("gatewayMac必须为12位HEX: " + mac);
        }
        return value;
    }

    private String normalizeVersion(String value) {
        return value == null ? null : value.trim().replace("0x", "").replace("0X", "").toUpperCase();
    }

    @Data
    @AllArgsConstructor
    public static class ResolvedFirmware {
        private VersionDO firmware;
        private String contentHex;
    }
}
