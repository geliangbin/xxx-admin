package com.nexloko.lkl.module.hotel.controller.admin.storegateway.vo;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class StoreGatewayPositionRespVO {
    private Long bindId;
    private Long storeId;
    private Long deviceId;
    private String deviceMac;
    private String deviceName;
    private String position;
    private String subType;
    private String hardwareVersion;
    private Integer onlineStatus;
    private LocalDateTime bindTime;
    /** 确认成功且类型为门锁的当前拓扑数；待确认命令不计入。 */
    private Integer confirmedLockCount;
    /** 有效拓扑总数（所有子设备，不含逻辑删除），作为解绑拦截依据之一。 */
    private Integer activeChildCount;
    /** 有效未确认拓扑数，不代表当前正在执行的命令表任务。 */
    private Integer pendingTopologyCount;
    private Boolean unbindAllowed;
}
