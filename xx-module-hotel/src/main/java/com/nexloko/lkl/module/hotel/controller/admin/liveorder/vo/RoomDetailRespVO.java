package com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.nexloko.lkl.framework.common.util.date.LocalDateTimeUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.guests.GuestsDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 房间详情响应 VO
 */
@Data
public class RoomDetailRespVO {

    /**
     * 入住单ID
     */
    private Long orderId;

    /**
     * 入住单编码
     */
    private String code;

    /**
     * 门店ID
     */
    private Long storeId;

    /**
     * 房间ID
     */
    private Long roomId;

    /**
     * 入住状态：0未知 1入住中 2已退房
     */
    private Integer status;

    /**
     * 入住时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime liveInAt;

    /**
     * 退房时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime liveOutAt;

    /**
     * 原订单ID
     */
    private Long originalOrderId;

    /**
     * 是否被换房替代：0否 1是
     */
    private Integer isReplaced;

    /**
     * 房间名称
     */
    private String roomName;

    /**
     * 楼栋ID
     */
    private Long buildId;

    /**
     * 楼层ID
     */
    private Long floorId;

    /**
     * 房型ID
     */
    private Long typeId;

    /**
     * 房间编号
     */
    private String num;

    /**
     * 房号
     */
    private String nickNum;

    /**
     * 房间启停状态
     */
    private String roomStatus;

    /**
     * 房间绑定设备ID
     */
    private String deviceId;

    /**
     * 清洁状态
     */
    private String cleanState;

    /**
     * 入住人列表
     */
    private List<GuestsDO> guestsList;

    /**
     * 制卡记录列表
     */
    private List<CardRecordDO> cardRecordList;

    /**
     * 门锁日志列表
     */
    private List<LogDO> lockLogList;
}