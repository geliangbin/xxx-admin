package com.nexloko.lkl.module.hotel.dal.dataobject.selfiot;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * 自有 IoT 网关 - 子设备拓扑关系。
 *
 * <p>h_room_device_bind 保存“房间当前绑定”；该表保存网关内部 F004 直连槽位、
 * BLE 直连状态和最近一次广播/透传状态，避免只靠 room_id + device_type 无法表达
 * “一个网关挂多把门锁”的真实拓扑。</p>
 */
@TableName("h_self_iot_gateway_topology")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class SelfIotGatewayTopologyDO extends BaseDO {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long storeId;
    private Long roomId;

    private Long gatewayBindId;
    private Long gatewayDeviceId;
    private String gatewayMac;

    private Long childBindId;
    private Long childDeviceId;
    private String childMac;
    private Integer childDeviceType;
    private String bindRole;
    private Integer positionNo;

    /** F004 直连槽位，协议 bit0 表示第 1 个直连设备；数据库按 0~7 存储。 */
    private Integer directIndex;
    /** 是否已配置到网关：0未配置 1已配置。 */
    private Integer configuredFlag;
    /** BLE 直连状态：0断开/离线 1连接/在线。 */
    private Integer directConnectStatus;
    private Integer onlineStatus;
    private Integer signalStrength;
    private String lastBroadcastHex;
    private String lastEventType;
    private String lastEventName;
    private String rawJson;
    private LocalDateTime lastReportTime;
    private LocalDateTime lastSeenTime;

    @TableField(value = "active_gateway_bind_id", insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private Long activeGatewayBindId;
    @TableField(value = "active_child_bind_id", insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private Long activeChildBindId;
    @TableField(value = "active_gateway_mac", insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private String activeGatewayMac;
    @TableField(value = "active_child_mac", insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private String activeChildMac;
    @TableField(value = "active_direct_index", insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private Integer activeDirectIndex;
}
