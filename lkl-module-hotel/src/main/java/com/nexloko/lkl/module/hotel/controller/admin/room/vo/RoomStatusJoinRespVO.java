package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import lombok.Data;

import java.util.Date;

@Data
public class RoomStatusJoinRespVO {

    // ---------------------------
    // 房间
    // ---------------------------
    private Long roomId;
    private Long storeId;
    private Long buildId;
    private Long floorId;
    private Long typeId;

    private String num;
    private String nickNum;
    private String status;
    /** 类型：0=正常房间，1=公用房间/公共区域 */
    private Integer type;
    private String deviceId;
    private String cleanState;
    private Integer liveStatus;
    private String power;

    // ---------------------------
    // 设备版本信息
    // ---------------------------
    private String hardwareVersion;
    private String firmwareVersion;

    // ---------------------------
    // 门店 / 楼栋 / 楼层 / 房型
    // ---------------------------
    private String storeName;
    private String storeCode;
    private String buildName;
    private String buildCode;
    private String floorName;
    private String floorCode;
    private String typeName;
    private String typeCode;

    // ---------------------------
    // 入住单
    // ---------------------------
    private Long liveOrderId;
    private String liveOrderCode;
    private Integer liveOrderStatus;
    private Date liveInAt;
    private Date liveOutAt;
    private Long originalOrderId;
    private Integer isReplaced;
}