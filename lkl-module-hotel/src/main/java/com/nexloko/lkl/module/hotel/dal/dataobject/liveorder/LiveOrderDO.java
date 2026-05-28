package com.nexloko.lkl.module.hotel.dal.dataobject.liveorder;

import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;

/**
 * 入住单 DO
 *
 * @author 耐克斯
 */
@TableName("h_live_order")
@KeySequence("h_live_order_seq") 
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LiveOrderDO extends BaseDO {

    /**
     * 主键ID
     */
    @TableId
    private Long id;
    /**
     * 订单编号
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
     * 入住状态 0:未知 1:入住中 2:已退房
     */
    private Integer status;
    /**
     * 入住时间
     */
    private LocalDateTime liveInAt;
    /**
     * 退房时间
     */
    private LocalDateTime liveOutAt;
    /**
     * 原订单ID（用于换房关联）
     */
    private Long originalOrderId;
    /**
     * 是否被换房替代：0=否, 1=是
     */
    private Integer isReplaced;
    /**
     * 备注
     */
    private String remark;


}