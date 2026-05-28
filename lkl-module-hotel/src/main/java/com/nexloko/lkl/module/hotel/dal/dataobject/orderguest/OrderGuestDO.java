package com.nexloko.lkl.module.hotel.dal.dataobject.orderguest;

import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;

/**
 * 入住单-客人关联 DO
 *
 * @author 耐克斯
 */
@TableName("h_order_guest")
@KeySequence("h_order_guest_seq") 
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderGuestDO extends BaseDO {

    /**
     * 主键ID
     */
    @TableId
    private Long id;
    /**
     * 入住单ID，关联 h_live_order.id
     */
    private Long orderId;
    /**
     * 客人ID，关联 h_guests.id
     */
    private Long guestId;
    /**
     * 实际入住时间
     */
    private LocalDateTime liveInAt;
    /**
     * 实际离店时间
     */
    private LocalDateTime liveOutAt;
    /**
     * 客人状态：0=未到, 1=已入住, 2=已离店
     */
    private Boolean status;
    /**
     * 是否主入住人（用于联系、账单等）
     */
    private Boolean isMain;


}