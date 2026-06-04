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
}