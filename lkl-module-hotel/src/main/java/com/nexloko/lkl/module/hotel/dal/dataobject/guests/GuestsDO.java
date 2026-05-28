package com.nexloko.lkl.module.hotel.dal.dataobject.guests;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.nexloko.lkl.framework.common.util.date.LocalDateTimeUtils;
import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;

/**
 * 入住人（客人） DO
 *
 * @author 耐克斯
 */
@TableName("h_guests")
@KeySequence("h_guests_seq") 
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GuestsDO extends BaseDO {

    /**
     * 主键ID
     */
    @TableId
    private Long id;
    /**
     * 入住订单id
     */
    @TableField("orderId")
    private Long orderId;
    /**
     * 姓名
     */
    private String name;


    /**
     * 门店ID
     */
    private Long storeId;
    /**
     * 手机号
     */
    private String phone;
    /**
     * 身份证或其他身份证明编号
     */
    private String idNumber;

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
     * 客人状态：0=未到, 1=已入住, 2=已离店
     */
    private Integer status;
    /**
     * 是否主入住人（用于联系、账单等）
     */
    private Integer isMain;
    /**
     * 删除标志（0代表存在 2代表删除）
     */
    private String delFlag;
    /**
     * 创建者
     */
    private String createBy;
    /**
     * 更新者
     */
    private String updateBy;
    /**
     * 备注
     */
    private String remark;


}