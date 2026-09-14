package com.nexloko.lkl.module.hotel.dal.dataobject.selfiot;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.time.LocalDateTime;

@TableName("h_self_iot_device_status")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class SelfIotDeviceStatusDO extends BaseDO {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private Long deviceId;
    private String deviceMac;
    private Long storeId;
    private Long roomId;
    private Long bindId;
    private Long gatewayDeviceId;
    private String gatewayMac;
    private Integer onlineStatus;
    private String workStatus;
    private Integer power;
    private Integer signalStrength;
    private String firmwareVersion;
    /** 网关 WiFi MCU 固件版本，来自 C1/01 wifiFirmwareVersionHex。 */
    private String wifiFirmwareVersion;
    /** 网关蓝牙/Mesh MCU 固件版本，来自 C1/01 meshFirmwareVersionHex。 */
    private String bluetoothFirmwareVersion;
    private String hardwareVersion;
    private String protocolVersion;
    private String lastPropertyJson;
    private String lastEventJson;
    private LocalDateTime lastReportTime;
    private LocalDateTime lastSeenTime;
    private Boolean deleted;
}
