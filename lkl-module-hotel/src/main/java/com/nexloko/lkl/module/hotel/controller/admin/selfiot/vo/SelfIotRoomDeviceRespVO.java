package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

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
    private Boolean gateway;
    private Boolean subDevice;
    private Boolean canControl;
    private Boolean canUpgrade;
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
    private LocalDateTime lastReportTime;
    private LocalDateTime lastSeenTime;
}
