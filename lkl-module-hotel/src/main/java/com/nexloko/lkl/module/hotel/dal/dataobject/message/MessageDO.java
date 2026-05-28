package com.nexloko.lkl.module.hotel.dal.dataobject.message;

import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;

/**
 * 消息列 DO
 *
 * @author 耐克斯
 */
@TableName("h_message")
@KeySequence("h_message_seq") 
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MessageDO extends BaseDO {

    /**
     * 序号
     */
    @TableId
    private Long id;
    /**
     * 申请表id
     */
    private Long requestId;
    /**
     * 酒店id
     */
    private Long storeId;
    /**
     * 入住订单id
     */
    private Long orderId;
    /**
     * 用户手机号
     */
    private String phone;
    /**
     * 标题
     */
    private String title;
    /**
     * 内容
     */
    private String content;
    /**
     * 类型（1=续住，2=预约清洁，3=换房，4=送物，5=开发票，6=退房）
     */
    private Integer type;
    /**
     * 状态（0=未读，1=已读）
     */
    private Integer status;
    /**
     * 接收角色，如 "guest", "staff"
     */
    private String targetRole;


}