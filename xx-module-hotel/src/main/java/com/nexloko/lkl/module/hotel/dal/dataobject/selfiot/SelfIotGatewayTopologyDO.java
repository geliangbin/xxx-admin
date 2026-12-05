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
 * <p>h_room_device_bind 保存“房间当前绑定”；该表独立保存“网关 -> 子设备”拓扑、F004 直连槽位、
 * BLE 直连状态和最近一次广播/透传状态。room_id/child_bind_id 允许为空，支持库存子设备先绑定网关、
 * 后绑定房间，避免把房间归属错误地当成网关拓扑的前置条件。</p>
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

    /**
     * 网关在 h_room_device_bind 中的业务绑定 ID。
     *
     * <p>网关允许尚未绑定门店/房间，此时该字段必须允许为 NULL，
     * 父子拓扑由 gateway_device_id + gateway_mac 作为稳定设备级关联。
     * insert/update 均显式写入 NULL，避免网关从“有房间绑定”切换为
     * “仅设备级拓扑”时残留历史 gateway_bind_id。</p>
     */
    @TableField(insertStrategy = FieldStrategy.ALWAYS, updateStrategy = FieldStrategy.ALWAYS)
    private Long gatewayBindId;
    private Long gatewayDeviceId;
    private String gatewayMac;

    private Long childBindId;
    private Long childDeviceId;
    private String childMac;
    private Integer childDeviceType;
    private String bindRole;
    private Integer positionNo;

    /** 关系类型：LOGICAL / BLE_DIRECT / BLE_SEARCH / MESH / RS485。 */
    private String linkMode;
    /**
     * 协议槽位号，从 1 开始；仅特定物理链路需要，纯逻辑拓扑必须为 NULL。
     *
     * <p>必须显式写 NULL。否则 MyBatis-Plus 默认 NOT_NULL 策略会在 INSERT/UPDATE 时忽略 null，
     * 数据库若存在历史默认值 0，会把 LOGICAL 拓扑错误地写成 0 号物理槽位。</p>
     */
    @TableField(insertStrategy = FieldStrategy.ALWAYS, updateStrategy = FieldStrategy.ALWAYS)
    private Integer slotNo;
    /**
     * F004 BLE 直连槽位索引，协议 bit0 表示第 1 个直连设备；仅 BLE_DIRECT 使用。
     * LOGICAL 拓扑必须为 NULL，避免触发 gateway + direct_index 唯一键冲突。
     */
    @TableField(insertStrategy = FieldStrategy.ALWAYS, updateStrategy = FieldStrategy.ALWAYS)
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
    @TableField(value = "active_child_device_id", insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private Long activeChildDeviceId;
}
