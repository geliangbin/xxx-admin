package com.nexloko.lkl.module.hotel.dal.dataobject.couponrecord;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.nexloko.lkl.framework.common.util.date.LocalDateTimeUtils;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * 权益券核销记录 DO。
 *
 * <p>每次核销都写一条记录，避免只更新 h_coupon.status 后无法追踪谁在什么时候核销了几张。</p>
 */
@TableName("h_coupon_verify_record")
@KeySequence("h_coupon_verify_record_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CouponRecordDO extends BaseDO {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 券 ID */
    @TableField("coupon_id")
    private Long couponId;

    /** 券类型 ID */
    @TableField("type_id")
    private Long typeId;

    /** 券类型名称快照 */
    private String type;

    /** 核销码 */
    private String code;

    /** 入住订单 ID */
    @TableField("orderId")
    private Long orderId;

    /** 入住订单编号，对应 h_live_order.code，接口返回用 */
    @TableField(exist = false)
    private String orderCode;

    /** 所属门店 */
    @TableField("store_id")
    private Long storeId;

    /** 本次核销数量 */
    @TableField("verify_count")
    private Integer verifyCount;

    /** 核销前已使用数量 */
    @TableField("before_count")
    private Integer beforeCount;

    /** 核销后已使用数量 */
    @TableField("after_count")
    private Integer afterCount;

    /** 核销人 */
    @TableField("verify_user")
    private String verifyUser;

    /** 核销时间 */
    @TableField("verify_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    private LocalDateTime verifyTime;

    /** 核销来源：1=PC后台，2=B端小程序，3=C端/其它 */
    @TableField("verify_source")
    private Integer verifySource;

    /** 备注 */
    private String remark;

    /** 门店名称，接口返回用 */
    @TableField(exist = false)
    private String storeName;
}
