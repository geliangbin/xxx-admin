package com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.nexloko.lkl.framework.common.util.date.LocalDateTimeUtils;
import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;

/**
 * 酒店制卡记录 DO
 *
 * @author jack
 */
@TableName("h_card_record")
@KeySequence("h_card_record_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CardRecordDO extends BaseDO {

    /**
     * 序号
     */
    @TableId
    private Long id;
    /**
     * 酒店id
     */
    private Long storeId;
    /**
     * 订单id
     */
    @TableField("orderId")
    private Long orderId;
    /**
     * 房间id
     */
    @TableField("roomId")
    private Long roomId;
    /**
     * 卡号
     */
    @TableField("cardNumber")
    private String cardNumber;
    /**
     * 发卡来源（B端NFC制卡/C端小程序制卡/写卡器发卡；历史手机NFC制卡/nfc按备注兼容拆分）
     */
    private String type;
    /**
     * 截止时间/有效时间
     */
    @TableField("validTime")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime validTime;
    /**
     * 基ID
     */
    @TableField("baseId")
    private String baseId;
    /**
     * 命令
     */
    private String cmd;
    /**
     * 状态（0=已过期，1=生效中，2=已重制，3=已失效，4=制卡失败，5=待写卡确认）
     */
    private Integer status;
    /**
     * 操作人
     */
    /**
     * 卡类型（制作房卡、楼层卡、楼栋卡、通卡/全通卡、离线制客房卡、多卡开门、临时制卡）
     */
    @TableField("cardType")
    private String cardType;
    /**
     * 卡内容（json格式）
     */
    @TableField("cardContent")
    private String cardContent;
    /**
     * 开门权限（普通卡/应急卡）
     */
    private String permission;

    /**
     * 备注，例如 C 端小程序自助续卡写入：客人自助续卡。
     */
    private String remark;

    /**
     * 楼层数组
     */
    @TableField("floorArr")
    private String floorArr;
    /**
     * 楼栋数组
     */

    @TableField("buildArr")
    private String buildArr;



    /**
     * 订单号，来自 h_live_order.code，仅用于列表展示，不映射数据库字段。
     */
    @TableField(exist = false)
    private String orderCode;

    /**
     * 房间号，优先取 h_room.nickNum，其次取 num/name，仅用于列表展示。
     */
    @TableField(exist = false)
    private String roomNo;

    /**
     * h_room.nickNum 原始房间号，仅用于关联查询返回和兼容展示。
     */
    @TableField(exist = false)
    private String roomNickNum;

    /**
     * h_room.num 原始房间序号/房号，仅用于关联查询返回和兼容展示。
     */
    @TableField(exist = false)
    private String roomNum;

    /**
     * 房间名称，仅用于列表展示。
     */
    @TableField(exist = false)
    private String roomName;

    /**
     * 操作人，优先取 updater，没有更新人时取 creator，仅用于列表展示。
     */
    @TableField(exist = false)
    private String operator;

    /**
     * 续房申请ID
     */
    @TableField(exist = false)
    private Long extensionId;

    /**
     * 楼层
     */
    @TableField(exist = false)
    private String floorArrName;

    /**
     * 楼栋
     */
    @TableField(exist = false)
    private String buildArrName;


}