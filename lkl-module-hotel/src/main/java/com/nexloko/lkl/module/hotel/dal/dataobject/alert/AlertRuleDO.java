package com.nexloko.lkl.module.hotel.dal.dataobject.alert;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.*;

/**
 * 飞房/异常预警规则 DO。
 */
@TableName("h_alert_rule")
@KeySequence("h_alert_rule_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AlertRuleDO extends BaseDO {

    @TableId
    private Long id;
    private Long storeId;
    private String ruleName;
    private String eventType;
    private Integer enableStatus;
    private Integer eventLevel;
    /** 时间窗口，单位分钟。用于聚合/统计类规则，默认 5。 */
    private Integer timeWindowMinutes;
    /** 触发次数阈值，默认 1。 */
    private Integer thresholdCount;
    /** 静默去重时间，单位分钟，默认 5。 */
    private Integer silenceMinutes;
    /** 是否微信服务号推送：0否 1是。 */
    private Integer notifyWechat;
    /** 是否短信兜底：0否 1是。预留字段。 */
    private Integer notifySms;
    /** 微信模板 ID。 */
    private String templateId;
    /** 模板点击跳转地址。 */
    private String detailUrl;
    /** 规则说明/备注。 */
    private String remark;
}
