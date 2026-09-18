package com.nexloko.lkl.module.hotel.dal.dataobject.selfiot;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * MQTT 调试平台 F0/04 网关-门锁关系。
 *
 * <p>该表是“联调视图”，故意不依赖 h_device、h_room_device_bind、门店、房间和正式拓扑。
 * 目的仅是回答调试页上的两个问题：当前网关在调试视图里有哪些门锁，以及本次绑定/解绑
 * 是否得到设备真实回执。正式酒店业务关系仍由 h_self_iot_gateway_topology / h_room_device_bind 维护。</p>
 */
@TableName("h_self_iot_mqtt_debug_f004_relation")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class SelfIotMqttDebugF004RelationDO extends BaseDO {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 12 位大写无分隔网关 MAC。 */
    private String gatewayMac;
    /** 12 位大写无分隔门锁 MAC。 */
    private String childMac;
    /** F0/04 当前占用槽位，1~20；绑定失败或解绑成功后置空以释放槽位。 */
    private Integer slotNo;

    /**
     * 0=PENDING_BIND, 1=BOUND, 2=PENDING_UNBIND, 3=UNBOUND,
     * 4=BIND_FAILED, 5=UNBIND_FAILED。
     */
    private Integer status;

    /** 来源：MQTT_DEBUG；历史正式拓扑只在查询视图中以 BUSINESS_TOPOLOGY 兼容展示。 */
    private String relationSource;

    private String lastCommandNo;
    private Long lastProtocolCommandId;
    private String lastResultCode;
    private String lastResultMsg;
    private String lastEventType;
    private String lastEventName;
    private LocalDateTime lastAckTime;
}
