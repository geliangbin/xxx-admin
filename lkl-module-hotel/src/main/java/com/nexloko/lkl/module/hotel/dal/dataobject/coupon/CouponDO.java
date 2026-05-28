package com.nexloko.lkl.module.hotel.dal.dataobject.coupon;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 核销劵 DO
 *
 * @author jack
 */
@TableName("h_coupon")
@KeySequence("h_coupon_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CouponDO extends BaseDO {

    /**
     * 序号
     */
    @TableId
    private Long id;

    @TableField("type_id")
    private Integer typeId;
    /**
     * 类型（早餐劵，下午茶）
     */
    private String type;

    @Schema(description = "开始时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("beginTime")
    private LocalDateTime beginTime;

    @Schema(description = "截止时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("endTime")
    private LocalDateTime endTime;
    /**
     * 使用状态（1=未使用，0=已使用）
     */
    private Boolean status;
    /**
     * 入住id
     */
    @TableField("orderId")
    private Long orderId;
    /**
     * 酒店id
     */
    private Long storeId;
    /**
     * 数量
     */
    private Integer number;
    /**
     * 核销码
     */
    private String code;
    /**
     * 核销人
     */
    @TableField("updateBy")
    private LocalDateTime updateBy;
    /**
     * 核销数量
     */
    @TableField("couponCount")
    private Integer couponCount;

}