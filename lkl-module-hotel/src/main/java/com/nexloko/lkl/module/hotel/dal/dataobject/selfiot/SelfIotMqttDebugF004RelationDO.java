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
 * 目的仅是回答调试页上的两个问题：当前网关在调试视图里有哪些<strong>已由设备回执确认</strong>的门锁，
 * 以及本次绑定/解绑是否得到设备真实终态回执。正式酒店业务关系仍由
 * h_self_iot_gateway_topology / h_room_device_bind 维护。</p>
 *
 * <p>2026-09 F0/04 新语义：status 只保存最后一次已确认物理状态：1=BOUND、3=UNBOUND。
 * 发起操作时只更新 last_protocol_command_id / last_command_no 等“本轮意图”字段，不提前把关系写成
 * pending/成功。历史 0/2/4/5 状态仅用于兼容旧数据读时归一。</p>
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
    /** F0/04 已确认绑定所占槽位，1~20；未绑定时必须为 null。 */
    private Integer slotNo;

    /**
     * 新写入语义：1=BOUND（C5/01 已确认）、3=UNBOUND（尚未绑定或 C5/02 已确认解绑）。
     * 0=PENDING_BIND、2=PENDING_UNBIND、4=BIND_FAILED、5=UNBIND_FAILED 仅保留用于历史数据兼容。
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
