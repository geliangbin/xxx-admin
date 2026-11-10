package com.nexloko.lkl.module.hotel.service.selfiot.impl;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceStatusDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.version.VersionDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceStatusMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotGatewayTopologyMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.version.VersionMapper;
import com.nexloko.lkl.module.hotel.service.selfiot.protocol.GatewayFirmwareVersionCodec;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;

/** 统一收敛设备实际版本上报，确保 h_device 与状态快照同步。 */
@Service
public class SelfIotFirmwareVersionReportService {

    @Resource private DeviceMapper deviceMapper;
    @Resource private SelfIotDeviceStatusMapper statusMapper;
    @Resource private SelfIotGatewayTopologyMapper topologyMapper;
    @Resource private VersionMapper versionMapper;

    /**
     * 网关 C1/01 上报的是一字节固件版本码时，按 version.version 的 1Byte 编码反查对应固件记录，
     * 将 h_device.firmware_version 写成业务固件版本 version.version，同时保留 wifi_firmware_version 原始字节值。
     */
    @Transactional(rollbackFor = Exception.class)
    public DeviceDO updateGatewaySnapshotByMac(String rawMac, String wifiFirmwareVersion,
                                               String bluetoothFirmwareVersion, LocalDateTime reportTime) {
        String mac = normalizeMac(rawMac);
        DeviceDO device = StrUtil.isBlank(mac) ? null : deviceMapper.selectByDeviceMac(mac);
        if (device == null) return null;

        String businessVersion = wifiFirmwareVersion;
        if (StrUtil.isNotBlank(wifiFirmwareVersion)) {
            Integer reportedCode = parseVersionCode(wifiFirmwareVersion);
            if (reportedCode != null) {
                // 不再依赖 otaVersionCode。实际下发与设备上报的 1B 都由 version.version 转换得到，
                // 因此回执反查也必须用同一个固件版本编码器，命中后写回业务展示版本 version.version。
                for (VersionDO candidate : versionMapper.selectGatewayOtaEnabledList(
                        device.getModelId(), device.getDeviceType(), normalizeVersion(device.getHardwareVersion()))) {
                    if (StrUtil.isBlank(candidate.getVersion())) continue;
                    try {
                        if (GatewayFirmwareVersionCodec.toFirmwareVersionByte(candidate.getVersion()) == reportedCode) {
                            businessVersion = StrUtil.isNotBlank(candidate.getVersion())
                                    ? candidate.getVersion() : wifiFirmwareVersion;
                            break;
                        }
                    } catch (IllegalArgumentException ignored) {
                        // 非一字节协议版本的历史记录不参与网关 OTA 回执反查。
                    }
                }
            }
        }
        return updateExisting(device, businessVersion, wifiFirmwareVersion, bluetoothFirmwareVersion, reportTime);
    }

    /**
     * 门锁 OTA 通过父网关 C4/01 透传回执收敛实际版本。
     * 只有回执 gatewayMac 与当前有效拓扑一致时才允许更新，避免串网关误写版本。
     */
    @Transactional(rollbackFor = Exception.class)
    public DeviceDO updateSubdeviceByGatewayReport(String rawGatewayMac, String rawChildMac,
                                                   String firmwareVersion, LocalDateTime reportTime) {
        String gatewayMac = normalizeMac(rawGatewayMac);
        String childMac = normalizeMac(rawChildMac);
        if (StrUtil.isBlank(gatewayMac) || StrUtil.isBlank(childMac)) return null;
        DeviceDO device = deviceMapper.selectByDeviceMac(childMac);
        if (device == null) return null;
        SelfIotGatewayTopologyDO topology = topologyMapper.selectActiveByChildDeviceId(device.getId());
        if (topology == null || !gatewayMac.equals(normalizeMac(topology.getGatewayMac()))) {
            return null;
        }
        return updateExisting(device, firmwareVersion, null, null, reportTime);
    }

    @Transactional(rollbackFor = Exception.class)
    public DeviceDO updateByMac(String rawMac, String firmwareVersion, String wifiFirmwareVersion,
                                String bluetoothFirmwareVersion, LocalDateTime reportTime) {
        String mac = normalizeMac(rawMac);
        if (StrUtil.isBlank(mac)) throw exception(HOTEL_SELF_IOT_FIRMWARE_VERSION_REPORT_515);
        DeviceDO device = deviceMapper.selectByDeviceMac(mac);
        if (device == null) return null;
        return updateExisting(device, firmwareVersion, wifiFirmwareVersion, bluetoothFirmwareVersion, reportTime);
    }

    private DeviceDO updateExisting(DeviceDO device, String firmwareVersion, String wifiFirmwareVersion,
                                    String bluetoothFirmwareVersion, LocalDateTime reportTime) {
        if (StrUtil.isNotBlank(firmwareVersion)) {
            String normalizedFirmwareVersion = firmwareVersion.trim();
            device.setFirmwareVersion(normalizedFirmwareVersion);
            deviceMapper.updateFirmwareVersionById(device.getId(), normalizedFirmwareVersion, "mqtt-firmware-report");
        }

        SelfIotDeviceStatusDO status = statusMapper.selectByDeviceId(device.getId());
        if (status != null) {
            statusMapper.updateFirmwareVersionsByDeviceId(
                    device.getId(),
                    StrUtil.isBlank(firmwareVersion) ? null : firmwareVersion.trim(),
                    StrUtil.isBlank(wifiFirmwareVersion) ? null : wifiFirmwareVersion.trim(),
                    StrUtil.isBlank(bluetoothFirmwareVersion) ? null : bluetoothFirmwareVersion.trim(),
                    reportTime == null ? LocalDateTime.now() : reportTime);
        }
        return device;
    }

    private Integer parseVersionCode(String value) {
        if (StrUtil.isBlank(value)) return null;
        String text = value.trim();
        try {
            if (text.matches("(?i)^0x[0-9a-f]{1,2}$")) return Integer.parseInt(text.substring(2), 16);
            if (text.matches("(?i)^[0-9a-f]{2}$")) return Integer.parseInt(text, 16);
            if (text.matches("^\\d{1,3}$")) {
                int number = Integer.parseInt(text);
                return number <= 255 ? number : null;
            }
        } catch (NumberFormatException ignored) {
            return null;
        }
        return null;
    }

    private String normalizeVersion(String value) {
        return value == null ? null : value.trim().toUpperCase();
    }

    private String normalizeMac(String mac) {
        return mac == null ? null : mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }
}
