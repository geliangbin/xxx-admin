package com.nexloko.lkl.module.hotel.dal.dataobject.iot;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 设备管理统一消息投影；原始正式数据仍保留在 h_self_iot_device_event / h_self_iot_command。 */
@TableName("iot_device_message_log")
@Data
@EqualsAndHashCode(callSuper = true)
public class IotDeviceMessageLogDO extends BaseDO {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private Long deviceId;
    private Long gatewayDeviceId;
    private String requestId;
    private String method;
    private Boolean upstream;
    private Boolean reply;
    private String paramsJson;
    private Integer code;
    private String msg;
    private String dataJson;
    private String rawHex;
    private String source;
    private LocalDateTime reportTime;
}
