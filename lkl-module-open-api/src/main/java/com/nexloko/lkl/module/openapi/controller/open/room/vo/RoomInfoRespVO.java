package com.nexloko.lkl.module.openapi.controller.open.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Schema(description = "第三方API - 房间信息响应")
@Data
public class RoomInfoRespVO {

    @Schema(description = "房间ID")
    private Long roomId;

    @Schema(description = "房间名称")
    private String roomName;

    @Schema(description = "绑定的门锁设备列表")
    private List<LockDevice> lockDevices;

    @Data
    @Schema(description = "门锁设备信息")
    public static class LockDevice {

        @Schema(description = "设备ID")
        private Long deviceId;

        @Schema(description = "设备MAC地址")
        private String deviceMac;

//        @Schema(description = "设备类型")
//        private Integer deviceType;

    }

}