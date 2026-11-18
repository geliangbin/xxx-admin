package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import com.nexloko.lkl.module.hotel.service.log.LockBroadcastSnapshotService;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Schema(description = "门锁当前版本、电量和最后广播时间")
public class LockBroadcastRespVO {

    private final String deviceMac;
    private final String hardware;
    private final String firmware;
    private final Integer power;
    private final LocalDateTime lastBroadcastTime;

    public static LockBroadcastRespVO fromDevice(DeviceDO device) {
        return device != null && DeviceTypeEnum.isDoorLock(device.getDeviceType())
                ? new LockBroadcastRespVO(device) : null;
    }

    private LockBroadcastRespVO(DeviceDO device) {
        this.deviceMac = device.getDeviceMac();
        var fields = LockBroadcastSnapshotService.broadcastFields(device);
        this.hardware = fields == null ? device.getHardwareVersion() : fields.hardware();
        this.firmware = fields == null ? device.getFirmwareVersion() : fields.firmware();
        this.power = fields == null ? device.getPower() : fields.power();
        this.lastBroadcastTime = fields == null ? null : device.getLastBroadcastTime();
    }
}
