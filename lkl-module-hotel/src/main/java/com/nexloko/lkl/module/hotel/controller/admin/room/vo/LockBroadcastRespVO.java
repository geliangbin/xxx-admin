package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LockBroadcastTimeSerializer;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import com.nexloko.lkl.module.hotel.service.log.LockBroadcastReadService.Observation;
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
    @JsonSerialize(using = LockBroadcastTimeSerializer.class)
    private final LocalDateTime lastBroadcastTime;

    public static LockBroadcastRespVO fromLatest(DeviceDO device, Observation observation) {
        return device != null && DeviceTypeEnum.isDoorLock(device.getDeviceType())
                ? new LockBroadcastRespVO(device, observation) : null;
    }

    private LockBroadcastRespVO(DeviceDO device, Observation observation) {
        this.deviceMac = device.getDeviceMac();
        this.hardware = observation == null ? device.getHardwareVersion() : observation.hardware();
        this.firmware = observation == null ? device.getFirmwareVersion() : observation.firmware();
        this.power = observation == null ? device.getPower() : observation.power();
        this.lastBroadcastTime = observation == null ? null : observation.observedAt();
    }
}
