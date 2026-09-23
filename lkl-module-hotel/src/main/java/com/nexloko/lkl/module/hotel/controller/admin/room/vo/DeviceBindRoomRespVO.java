package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理后台 - 房间设备绑定统计中的房间明细 VO")
@Data
public class DeviceBindRoomRespVO {

    @Schema(description = "房间ID", example = "1")
    private Long roomId;

    @Schema(description = "楼栋名称", example = "1栋")
    private String buildName;

    @Schema(description = "楼层名称", example = "3楼")
    private String floorName;

    @Schema(description = "房间别名", example = "301房")
    private String roomNickNum;

    @Schema(description = "房间号", example = "301")
    private String roomNum;

    @Schema(description = "房间启停状态：0停用 1启用", example = "1")
    private String roomStatus;

    @Schema(description = "已绑定设备MAC，多个用、分隔", example = "C51EFC2C8902")
    private String deviceMac;

    @Schema(description = "已绑定设备硬件版本，多个用、分隔；未知则空", example = "11")
    private String hardwareVersion;
}
