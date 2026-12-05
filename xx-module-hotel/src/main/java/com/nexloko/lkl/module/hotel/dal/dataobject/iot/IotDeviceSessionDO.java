package com.nexloko.lkl.module.hotel.dal.dataobject.iot;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * MQTT 设备在线会话 DO。
 *
 * <p>本表不参与三元组下发，后续接 EMQX Webhook / Rule Engine 后更新。</p>
 */
@TableName("iot_device_session")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class IotDeviceSessionDO extends BaseDO {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long authId;

    private String productKey;

    private Long deviceDbId;

    private String deviceMac;

    private String clientId;

    private String username;

    /** 在线状态：0离线，1在线 */
    private Integer onlineStatus;

    private LocalDateTime connectedAt;

    private LocalDateTime disconnectedAt;

    private LocalDateTime lastSeenAt;

    /** 最近一次收到 C1/01 网关定时心跳的后台接收时间。 */
    private LocalDateTime heartbeatLastSeenAt;

    /** 当前心跳离线判定截止时间：超过该时间仍未收到新心跳则允许 Redis 租约过期事件判离线。 */
    private LocalDateTime heartbeatDeadlineAt;

    /** 当前在线状态的最近证据来源：EMQX_CONNECTED/EMQX_DISCONNECTED/HEARTBEAT/HEARTBEAT_TIMEOUT。 */
    private String onlineSource;

    private String nodeName;

    private String peerHost;

    private String sockHost;

    private String protoName;

    private Integer protoVer;

    private Integer keepalive;

    private Integer cleanStart;

    private String disconnectReason;

    private Long rxBytes;

    private Long txBytes;

    private Long rxMessages;

    private Long txMessages;

}
