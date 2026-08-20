package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
public class SelfIotRoomDeviceRespVO {
    private Long bindId;
    private Long storeId;
    private Long roomId;
    private Long buildId;
    private Long floorId;
    private Long deviceId;
    private String deviceMac;
    private String deviceSn;
    private String deviceName;
    private String productName;
    private Integer deviceType;
    private String deviceTypeName;
    /** 绑定槽位：GATEWAY / MASTER_LOCK / POWER_SWITCH 等，仅用于房间绑定，不再作为“设备型号角色”展示。 */
    private String bindRole;
    private String bindRoleName;
    private Integer positionNo;
    private Integer primaryFlag;
    private Long modelId;
    private Long gatewayBindId;
    private Long gatewayDeviceId;
    private String gatewayMac;
    private Integer bindSource;
    private String bindSourceName;
    private String controlChannel;
    /** 网关拓扑表ID，子设备才有。 */
    private Long topologyId;
    /** F004直连槽位：0表示bit0/第1把门锁。 */
    private Integer directIndex;
    private Integer configuredFlag;
    private Integer directConnectStatus;
    private String lastBroadcastHex;
    private Boolean gateway;
    private Boolean subDevice;
    private Boolean canControl;
    private Boolean canConfig;
    private Boolean canUpgrade;
    private Boolean canUnbind;
    private Boolean externalSourceLocked;
    private String manageMessage;
    private List<String> controlActions;
    private Integer onlineStatus;
    private String workStatus;
    private Integer power;
    private Integer signalStrength;
    private String protocolVersion;
    private String hardwareVersion;
    private String firmwareVersion;
    private Map<String, Object> lastProperty;
    private Map<String, Object> lastEvent;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime lastReportTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime lastSeenTime;
}
