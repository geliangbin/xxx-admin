package com.nexloko.lkl.module.hotel.dal.dataobject.chatrecord;

import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;

/**
 * 送物聊天记录 DO
 *
 * @author 耐克斯
 */
@TableName("h_chat_record")
@KeySequence("h_chat_record_seq") 
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatRecordDO extends BaseDO {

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
     * 类型（0=前台发送，1=客户发送）
     */
    private Integer type;
    /**
     * 消息内容
     */
    private String text;

    /**
     * 客户手机号
     */
    private String phone;

    /**
     * 客服数组字符串
     */
    @TableField("contentArr1")
    private String contentArr1;
    /**
     * 状态（0=未读，1=已读，2=已拒绝）
     */
    private Integer status;
    /**
     * 信息类型（0=文本聊天，1=工单，2=文件，3=图片）
     */
    private Integer messageType;
    /**
     * 存储各类型特有参数,比如postfix文件后缀/raw_Name原文件名/size文件大小
     */
    private String arguments;


}