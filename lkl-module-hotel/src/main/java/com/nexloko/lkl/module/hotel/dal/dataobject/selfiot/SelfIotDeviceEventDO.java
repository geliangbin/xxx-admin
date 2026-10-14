package com.nexloko.lkl.module.hotel.dal.dataobject.selfiot;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.time.LocalDateTime;

@TableName("h_self_iot_device_event")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class SelfIotDeviceEventDO extends BaseDO {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private Long deviceId;
    private String deviceMac;
    private Long storeId;
    private Long roomId;
    private Long bindId;
    private String gatewayMac;
    private String productKey;
    private String topic;
    private String topicGatewayMac;
    private Boolean topicGatewayMacMatched;
    private String eventType;
    private String eventName;
    private String eventCode;
    private String eventCategory;
    private Long logId;
    private String logIdHex;
    /** MQTT 设备当前连接的 connected_at epochMillis；用于把会重置的 logId 限定在单次会话内幂等。 */
    private Long mqttSessionEpoch;
    private String logType;
    private String logSubType;
    private String contentHex;
    private String rawPayloadHex;
    private Boolean commandAckMatched;
    private String matchedCommandNo;
    private String payloadJson;
    private LocalDateTime reportTime;
    private LocalDateTime receiveTime;
    /** 自有门锁日志 Mongo 投影：0待处理、1完成、2忽略、3安全/协议拒绝、-1技术故障延迟重试、-2等待拓扑/房间/门店/租户主数据恢复。 */
    private Integer lockLogSyncStatus;
    private String lockLogSyncError;
    private LocalDateTime lockLogSyncTime;
    /** 告警投影：0待处理，1完成，2非B1无需告警，-1待补偿。 */
    private Integer lockLogAlertStatus;
    private String lockLogAlertError;
    private LocalDateTime lockLogAlertTime;
    private Boolean deleted;
}
