package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理后台 - 设备绑定房间信息 Response VO")
@Data
public class RoomDeviceBindInfoRespVO {

    @Schema(description = "房间ID", example = "1175")
    private Long id;

    @Schema(description = "门店ID", example = "35")
    private Long storeId;

    @Schema(description = "门店名称", example = "耐克斯")
    private String storeName;

    @Schema(description = "楼栋ID", example = "1")
    private Long buildId;

    @Schema(description = "楼栋名称", example = "银台大厦酒店1栋")
    private String buildName;

    @Schema(description = "楼层ID", example = "11")
    private Long floorId;

    @Schema(description = "楼层名称", example = "1层")
    private String floorName;

    @Schema(description = "楼层号", example = "1")
    private Integer floorNumber;

    @Schema(description = "房间号", example = "101")
    private String num;

    @Schema(description = "房间别名", example = "101")
    private String nickNum;

    @Schema(description = "设备ID / 门锁ID", example = "LOCK001")
    private String deviceId;

    @Schema(description = "设备MAC / 门锁MAC", example = "C51EFC2C8902")
    private String deviceMac;

    @Schema(description = "是否已经绑定", example = "true")
    private Boolean bound;

    @Schema(description = "当前登录账号是否可以查看绑定位置并确认换绑", example = "true")
    private Boolean canRebind;

    @Schema(description = "是否因为无原门店权限而隐藏绑定位置", example = "false")
    private Boolean permissionDenied;

    @Schema(description = "绑定提示文案", example = "该门锁已经绑定")
    private String bindMessage;
}