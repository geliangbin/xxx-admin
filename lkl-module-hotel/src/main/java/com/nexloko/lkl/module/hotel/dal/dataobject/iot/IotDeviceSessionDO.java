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
