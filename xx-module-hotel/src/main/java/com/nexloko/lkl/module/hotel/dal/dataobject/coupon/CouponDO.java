package com.nexloko.lkl.module.hotel.dal.dataobject.coupon;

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
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * 酒店权益券 / 核销券 DO
 *
 * <p>
 * 一条 h_coupon 代表一次发放给某个入住订单的券。number 表示总可用数量，couponCount 表示已核销数量。
 * 当 couponCount >= number 时，status 置为 0 已使用；否则 status 为 1 未使用。
 * </p>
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

    /** 主键 */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 券类型 ID，对应 h_coupon_type.id */
    @TableField("type_id")
    private Long typeId;

    /** 券类型名称快照，例如：早餐券、下午茶、延迟退房券 */
    private String type;

    /** 生效时间 */
    @Schema(description = "开始时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @TableField("beginTime")
    private LocalDateTime beginTime;

    /** 失效时间 */
    @Schema(description = "截止时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @TableField("endTime")
    private LocalDateTime endTime;

    /** 使用状态：1=未使用，0=已使用，2=已过期 */
    private Integer status;

    /** 入住订单 ID */
    @TableField("orderId")
    private Long orderId;

    /** 发放给哪个住客手机号；C 端按该手机号回查自己的权益券 */
    @TableField("phone")
    private String phone;

    /** 入住订单编号，对应 h_live_order.code，接口返回用 */
    @TableField(exist = false)
    private String orderCode;

    /** 所属门店 ID */
    @TableField("store_id")
    private Long storeId;

    /** 发放数量 / 总可核销数量 */
    private Integer number;

    /** 核销码，门店内唯一 */
    private String code;

    /** 已核销数量 */
    @TableField("couponCount")
    private Integer couponCount;

    /** 最近一次核销人 */
    @TableField("verify_user")
    private String verifyUser;

    /** 最近一次核销时间 */
    @TableField("verify_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    private LocalDateTime verifyTime;

    /** 最近一次核销来源：1=PC后台，2=B端小程序，3=C端/其它 */
    @TableField("verify_source")
    private Integer verifySource;

    /** 备注 */
    private String remark;

    /** 核销开始时间（格式：HH:mm） */
    @TableField("verify_start_time")
    private String verifyStartTime;

    /** 核销结束时间（格式：HH:mm） */
    @TableField("verify_end_time")
    private String verifyEndTime;

    /** 剩余数量，接口返回用 */
    @TableField(exist = false)
    private Integer remainingCount;

    /** 门店名称，接口返回用 */
    @TableField(exist = false)
    private String storeName;

    /** 住客姓名，接口返回用 */
    @TableField(exist = false)
    private String guestName;

    /** 住客手机号，接口返回用 */
    @TableField(exist = false)
    private String guestPhone;

    /** 房间名称或房号，接口返回用 */
    @TableField(exist = false)
    private String roomName;
}