package com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 房间设备绑定信息 Response VO")
@Data
public class RoomDeviceBindInfoRespVO {

    private Long bindId;

    private Long storeId;

    private String storeName;

    private Long roomId;

    private String roomNum;

    private String roomNickNum;

    private Long buildId;

    private String buildName;

    private Long floorId;

    private String floorName;

    private Long deviceId;

    private String deviceMac;

    private String deviceSn;

    private String deviceName;

    private Integer deviceType;

    private String deviceTypeName;

    private String productName;

    private String bindRole;

    private String bindRoleName;

    private Integer positionNo;

    private Integer primaryFlag;

    private LocalDateTime bindTime;

    @Schema(description = "是否已经绑定", example = "true")
    private Boolean bound;

    @Schema(description = "当前登录账号是否可以查看绑定位置并确认换绑", example = "true")
    private Boolean canRebind;

    @Schema(description = "是否因为无原门店权限而隐藏绑定位置", example = "false")
    private Boolean permissionDenied;

    @Schema(description = "绑定提示文案", example = "该门锁已经绑定")
    private String bindMessage;
}