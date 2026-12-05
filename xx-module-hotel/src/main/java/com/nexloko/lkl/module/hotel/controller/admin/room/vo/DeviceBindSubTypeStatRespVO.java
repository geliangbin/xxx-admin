package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理后台 - 房间设备按类型绑定统计中的子类型统计 VO")
@Data
public class DeviceBindSubTypeStatRespVO {

    @Schema(description = "子类型：BLE 蓝牙 / WIFI 联网", example = "BLE")
    private String subType;

    @Schema(description = "子类型名称", example = "蓝牙取电开关")
    private String subTypeName;

    @Schema(description = "当前门店已绑定该子类型设备的房间数", example = "5")
    private Integer boundCount;

    @Schema(description = "诊断备注：UNKNOWN 时展示实际查到的 hardware_version 取值（用于核对枚举），正常子类型为空", example = "实际硬件版本: 09,13")
    private String remark;
}
