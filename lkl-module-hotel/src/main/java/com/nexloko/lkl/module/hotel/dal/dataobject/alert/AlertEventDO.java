package com.nexloko.lkl.module.hotel.dal.dataobject.alert;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 飞房/异常告警事件 DO。
 */
@TableName("h_alert_event")
@KeySequence("h_alert_event_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AlertEventDO extends BaseDO {

    @TableId
    private Long id;
    private Long storeId;
    private Long roomId;
    private String roomNo;
    private String deviceMac;
    private String eventType;
    private Integer eventLevel;
    private String eventTitle;
    /**
     * 面向酒店员工/B端小程序展示的简短说明。
     *
     * <p>禁止写入 MAC、messageId、内部枚举、日志摘要等技术排查信息；
     * 技术证据继续保存在 eventContent 中，供后台排障使用。</p>
     */
    private String eventBrief;
    private String eventContent;
    private Long sourceLogId;
    private String sourceMongoId;
    private String messageId;
    private LocalDateTime eventTime;
    /** 0未处理 1已处理 2已忽略。 */
    private Integer status;
    /** 0未推送 1已推送 2推送失败。 */
    private Integer notifyStatus;
    private Long handleUserId;
    private String handleUserName;
    private LocalDateTime handleTime;
    private String handleRemark;
}
