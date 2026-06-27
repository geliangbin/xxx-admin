package com.nexloko.lkl.module.hotel.dal.dataobject.alert;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 消息推送记录 DO。
 */
@TableName("h_notify_record")
@KeySequence("h_notify_record_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotifyRecordDO extends BaseDO {

    @TableId
    private Long id;
    private Long storeId;
    private Long alertEventId;
    /** WECHAT_MP / SMS / SYSTEM。 */
    private String channel;
    private Long receiverUserId;
    private String receiverName;
    private String receiverPhone;
    private String openid;
    private String templateId;
    private String templateData;
    /** 0待发送 1成功 2失败 3跳过。 */
    private Integer sendStatus;
    private LocalDateTime sendTime;
    private String failReason;
    private Integer retryCount;
    private LocalDateTime nextRetryTime;
}
