package com.nexloko.lkl.module.hotel.service.iot.remote;

import lombok.Data;

/** 查询投影：仅受信任的正式房间绑定和已确认物理拓扑。 */
@Data
public class SelfRemoteLockView {
    private Long storeId;
    private Long roomId;
    private Long gatewayDeviceId;
    private Long lockDeviceId;
    private Long lockBindId;
    private String gatewayMac;
    private String lockMac;
    private String gatewayName;
    private String lockName;
    private Integer lockOnline;
    /** 网关状态取 MQTT 真实会话，不能用门锁 BLE 状态代替。 */
    private boolean gatewayOnline;
    /** 网关独占一行；没有门锁时也可以展示此绑定网关。 */
    private boolean gatewayOnly;
    /** 后台物理绑定 ACK 已经确认有效。 */
    private boolean physicalConfirmed;
    private java.time.LocalDateTime lockLastSeenTime;
    private Integer configuredFlag;
    private String linkMode;
    /** 网关在线且门锁BLE实时在线且物理绑定有效。 */
    private boolean ready;
    /** 门店协议配置经人工联调确认并启用，才能真正发送开锁。 */
    private boolean unlockEnabled;
    /** 非敏感的业务诊断信息；禁用时说明具体是哪项门店/门锁校验未通过。 */
    private String unlockDisabledReason;
}
