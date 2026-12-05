package com.nexloko.lkl.module.hotel.dal.dataobject.alert;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.*;

/**
 * 告警接收人配置 DO。
 */
@TableName("h_alert_receiver")
@KeySequence("h_alert_receiver_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AlertReceiverDO extends BaseDO {

    @TableId
    private Long id;
    private Long storeId;
    private Long userId;
    private String receiverName;
    private String phone;
    private String roleName;
    /** 0禁用 1启用。 */
    private Integer enableStatus;
    /** 逗号分隔事件类型；为空表示全部。 */
    private String receiveEventTypes;
    /** 逗号分隔等级；为空表示全部。 */
    private String receiveLevels;
    private String remark;
}
