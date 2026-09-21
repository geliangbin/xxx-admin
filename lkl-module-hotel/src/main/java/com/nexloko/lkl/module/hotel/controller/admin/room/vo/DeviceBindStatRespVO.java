package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Schema(description = "管理后台 - 房间设备按类型绑定统计 Response VO")
@Data
public class DeviceBindStatRespVO {

    @Schema(description = "设备类型：1门锁 2干接点模块 4取电开关 5蓝牙485模块 7网关", example = "1")
    private Integer deviceType;

    @Schema(description = "设备类型名称", example = "门锁")
    private String deviceTypeName;

    @Schema(description = "当前门店已绑定该类型设备的房间数", example = "10")
    private Integer boundCount;

    @Schema(description = "当前门店未绑定该类型设备的房间数", example = "20")
    private Integer unboundCount;

    @Schema(description = "已绑定的房间列表")
    private List<DeviceBindRoomRespVO> boundRooms;

    @Schema(description = "未绑定的房间列表")
    private List<DeviceBindRoomRespVO> unboundRooms;

    @Schema(description = "子类型绑定统计（仅取电开关/网关有值），按 BLE(WIFI) 细分已绑定房间数")
    private List<DeviceBindSubTypeStatRespVO> subTypeStats;
}
