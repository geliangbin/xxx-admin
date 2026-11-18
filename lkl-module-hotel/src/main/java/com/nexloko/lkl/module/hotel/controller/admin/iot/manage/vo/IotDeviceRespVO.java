package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LockBroadcastTimeSerializer;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class IotDeviceRespVO {
    private Long id;
    private String deviceMac;
    private String deviceName;
    private Long productId;
    private String productName;
    private String productKey;
    /** 产品状态，设备详情首屏复用，避免前端再次查询产品。 */
    private Integer productStatus;
    /** 产品协议类型，例如 mqtt / modbus_tcp_client。 */
    private String productProtocolType;
    /** 连接形态：0直连/独立、1网关子设备、2网关。 */
    private Integer deviceType;
    /** 业务硬件类型：1门锁、4取电、7网关等。 */
    private Integer businessDeviceType;
    private String nickname;
    private String picUrl;
    private Long gatewayId;
    private String gatewayMac;
    /**
     * MQTT 实时在线状态：0 离线，1 在线。
     *
     * <p>该字段只表达连接态，不再与 activationStatus 混用。</p>
     */
    private Integer onlineStatus;
    /**
     * 兼容旧 IoT 页面状态字典：1 在线，2 离线。
     * 设备管理场景不再返回 0（未激活）。
     */
    private Integer state;
    private LocalDateTime onlineTime;
    private LocalDateTime offlineTime;
    /** 网关最近一次 C1/01 心跳后台接收时间。 */
    private LocalDateTime heartbeatLastSeenAt;
    /** 当前心跳离线判定截止时间。 */
    private LocalDateTime heartbeatDeadlineAt;
    /** 当前在线状态最近证据来源。 */
    private String onlineSource;
    private LocalDateTime activeTime;
    private LocalDateTime createTime;
    private String ip;
    /** 最新有效电量百分比，0-100；255/异常值统一返回 null。 */
    private Integer power;
    /** 最近一次电量/状态上报时间。 */
    private LocalDateTime powerReportTime;
    /** 最近一次可核验的门锁广播及该次广播的电量，仅门锁返回。 */
    @JsonSerialize(using = LockBroadcastTimeSerializer.class)
    private LocalDateTime lastBroadcastTime;
    private Integer broadcastPower;
    /** 兼容旧页面的通用固件版本字段。 */
    private String firmwareVersion;
    /** WiFi 固件版本：网关返回，非网关一般为空。 */
    private String wifiFirmwareVersion;
    /** 蓝牙固件版本：网关返回 Mesh/BLE MCU 版本；门锁返回自身 BLE 固件版本。 */
    private String bluetoothFirmwareVersion;
    private String deviceSecret;
    private String mqttClientId;
    private String mqttUsername;
    private String mqttPassword;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private Long areaId;
    private String area;
    private String address;
    private String serialNumber;
    private Object config;
    private List<Long> groupIds;

    /** 酒店房间绑定上下文（可为空，设备级网关拓扑不强依赖房间）。 */
    private Long bindId;
    /** 当前有效设备业务绑定（h_room_device_bind）的所属门店 ID；与网关拓扑中的父网关归属不同。 */
    private Long storeId;
    /** 由 storeId 查询真实门店名称；名称不可用时返回包含 ID 的说明。 */
    private String storeName;
    private Long roomId;
    private String roomName;
    private String roomNum;
    private String roomNickNum;
    private String bindRole;
    private Integer positionNo;

    /** 仅用于网关门锁候选状态搜索；不代表最终可提交成功。 */
    private String gatewayBindingStatus;
    private String gatewayBindingReason;
    private Long bindingGatewayId;
    private String bindingGatewayMac;
    private String bindingGatewayName;
    private String bindingGatewayStoreName;
    private String bindingGatewayRoomName;

    /** 网关拓扑信息。 */
    private Long topologyId;
    private String topologyLinkMode;
    private Integer topologySlotNo;
    private Integer topologyConfiguredFlag;
    private Integer topologyOnlineStatus;
    /** 仅网关设备返回当前有效子设备数量。 */
    private Integer subDeviceCount;
}
