package com.nexloko.lkl.module.hotel.dal.mysql.selfiot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceStatusDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;

@Mapper
public interface SelfIotDeviceStatusMapper extends BaseMapperX<SelfIotDeviceStatusDO> {
    default SelfIotDeviceStatusDO selectByDeviceId(Long deviceId) {
        if (deviceId == null) return null;
        return selectOne(new LambdaQueryWrapper<SelfIotDeviceStatusDO>()
                .eq(SelfIotDeviceStatusDO::getDeviceId, deviceId)
                .eq(SelfIotDeviceStatusDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    default SelfIotDeviceStatusDO selectByBindId(Long bindId) {
        if (bindId == null) return null;
        return selectOne(new LambdaQueryWrapper<SelfIotDeviceStatusDO>()
                .eq(SelfIotDeviceStatusDO::getBindId, bindId)
                .eq(SelfIotDeviceStatusDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    default SelfIotDeviceStatusDO selectByDeviceMac(String deviceMac) {
        String mac = normalizeMac(deviceMac);
        if (mac == null) return null;
        return selectOne(new LambdaQueryWrapper<SelfIotDeviceStatusDO>()
                .eq(SelfIotDeviceStatusDO::getDeviceMac, mac)
                .eq(SelfIotDeviceStatusDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    default int updateLastSeenByDeviceId(Long deviceId, String lastEventJson, LocalDateTime reportTime) {
        if (deviceId == null) return 0;
        LocalDateTime effectiveReportTime = reportTime == null ? LocalDateTime.now() : reportTime;
        LambdaUpdateWrapper<SelfIotDeviceStatusDO> wrapper = new LambdaUpdateWrapper<SelfIotDeviceStatusDO>()
                .set(SelfIotDeviceStatusDO::getOnlineStatus, 1)
                .set(lastEventJson != null, SelfIotDeviceStatusDO::getLastEventJson, lastEventJson)
                .set(SelfIotDeviceStatusDO::getLastReportTime, effectiveReportTime)
                .set(SelfIotDeviceStatusDO::getLastSeenTime, LocalDateTime.now())
                .eq(SelfIotDeviceStatusDO::getDeviceId, deviceId)
                .eq(SelfIotDeviceStatusDO::getDeleted, false)
                .and(w -> w.isNull(SelfIotDeviceStatusDO::getLastReportTime)
                        .or().le(SelfIotDeviceStatusDO::getLastReportTime, effectiveReportTime));
        return update(null, wrapper);
    }

    /**
     * 仅同步运行在线态和 lastSeen，不整行回写快照，避免版本上报/旧对象把 ONLINE 又覆盖成 OFFLINE。
     */
    default int updateOnlineStatusByDeviceId(Long deviceId, Integer onlineStatus, LocalDateTime seenTime) {
        if (deviceId == null || onlineStatus == null) return 0;
        LocalDateTime effectiveSeenTime = seenTime == null ? LocalDateTime.now() : seenTime;
        return update(null, new LambdaUpdateWrapper<SelfIotDeviceStatusDO>()
                .set(SelfIotDeviceStatusDO::getOnlineStatus, onlineStatus)
                .set(SelfIotDeviceStatusDO::getLastSeenTime, effectiveSeenTime)
                .eq(SelfIotDeviceStatusDO::getDeviceId, deviceId)
                .eq(SelfIotDeviceStatusDO::getDeleted, false));
    }

    /** 仅更新版本字段，不触碰 online_status/work_status 等运行态字段。 */
    default int updateFirmwareVersionsByDeviceId(Long deviceId, String firmwareVersion,
                                                 String wifiFirmwareVersion, String bluetoothFirmwareVersion,
                                                 LocalDateTime reportTime) {
        if (deviceId == null) return 0;
        LambdaUpdateWrapper<SelfIotDeviceStatusDO> wrapper = new LambdaUpdateWrapper<SelfIotDeviceStatusDO>()
                .set(firmwareVersion != null && !firmwareVersion.trim().isEmpty(),
                        SelfIotDeviceStatusDO::getFirmwareVersion, firmwareVersion)
                .set(wifiFirmwareVersion != null && !wifiFirmwareVersion.trim().isEmpty(),
                        SelfIotDeviceStatusDO::getWifiFirmwareVersion, wifiFirmwareVersion)
                .set(bluetoothFirmwareVersion != null && !bluetoothFirmwareVersion.trim().isEmpty(),
                        SelfIotDeviceStatusDO::getBluetoothFirmwareVersion, bluetoothFirmwareVersion)
                .set(reportTime != null, SelfIotDeviceStatusDO::getLastReportTime, reportTime)
                .set(SelfIotDeviceStatusDO::getLastSeenTime, LocalDateTime.now())
                .eq(SelfIotDeviceStatusDO::getDeviceId, deviceId)
                .eq(SelfIotDeviceStatusDO::getDeleted, false);
        return update(null, wrapper);
    }

    /** C1/01 网关状态包同时维护 WiFi 与蓝牙/Mesh 两套固件版本。 */
    default int updateGatewayFirmwareByMac(String deviceMac, String wifiFirmwareVersion,
                                           String bluetoothFirmwareVersion, LocalDateTime reportTime) {
        String mac = normalizeMac(deviceMac);
        if (mac == null) return 0;
        LambdaUpdateWrapper<SelfIotDeviceStatusDO> wrapper = new LambdaUpdateWrapper<SelfIotDeviceStatusDO>()
                .set(wifiFirmwareVersion != null && !wifiFirmwareVersion.trim().isEmpty(),
                        SelfIotDeviceStatusDO::getWifiFirmwareVersion, wifiFirmwareVersion)
                .set(bluetoothFirmwareVersion != null && !bluetoothFirmwareVersion.trim().isEmpty(),
                        SelfIotDeviceStatusDO::getBluetoothFirmwareVersion, bluetoothFirmwareVersion)
                .set(reportTime != null, SelfIotDeviceStatusDO::getLastReportTime, reportTime)
                .set(SelfIotDeviceStatusDO::getLastSeenTime, LocalDateTime.now())
                .eq(SelfIotDeviceStatusDO::getDeviceMac, mac)
                .eq(SelfIotDeviceStatusDO::getDeleted, false);
        return update(null, wrapper);
    }

    static String normalizeMac(String mac) {
        if (mac == null) return null;
        String value = mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
        return value.isEmpty() ? null : value;
    }
}
