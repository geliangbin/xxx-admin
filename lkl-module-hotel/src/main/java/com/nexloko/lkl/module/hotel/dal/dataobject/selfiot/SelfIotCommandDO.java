package com.nexloko.lkl.module.hotel.dal.dataobject.selfiot;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.time.LocalDateTime;

@TableName("h_self_iot_command")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class SelfIotCommandDO extends BaseDO {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String commandNo;
    /** MQTT二进制协议中的4字节无符号指令ID。 */
    private Long protocolCommandId;
    private Long storeId;
    private Long roomId;
    private Long bindId;
    private Long deviceId;
    private String deviceMac;
    private Long gatewayDeviceId;
    private String gatewayMac;
    private String commandType;
    private String commandName;
    private String action;
    /** ACK模式：STRICT/PROGRESS/READBACK/STATE/TRIGGER/NONE。 */
    private String ackMode;
    /** 命令来源：BUSINESS/DEBUG/SYSTEM。 */
    private String sourceType;
    private String payloadJson;
    private Integer status;
    private Integer retryCount;
    private Integer maxRetry;
    private LocalDateTime expireTime;
    private LocalDateTime sendTime;
    private LocalDateTime ackTime;
    private String resultCode;
    private String resultMsg;
    private String resultJson;
    private Boolean deleted;
}
