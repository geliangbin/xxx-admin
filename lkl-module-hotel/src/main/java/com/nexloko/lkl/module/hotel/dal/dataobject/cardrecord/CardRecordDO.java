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
     * 类型（nfc/写卡器）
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
     * 状态（0=已过期，1=生效中，2=已重制，3=待生效）
     */
    private Integer status;
    /**
     * 操作人
     */
    /**
     * 卡类型（楼层卡、楼栋卡、全通卡、升级卡、测试卡）
     */
    @TableField("cardType")
    private String cardType;
    /**
     * 卡内容（json格式）
     */
    @TableField("cardContent")
    private String cardContent;
    /**
     * 权限（应急开门/普通开门）
     */
    private String permission;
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


}