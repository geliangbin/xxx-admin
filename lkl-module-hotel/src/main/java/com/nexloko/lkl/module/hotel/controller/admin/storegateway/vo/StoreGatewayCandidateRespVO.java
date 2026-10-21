package com.nexloko.lkl.module.hotel.controller.admin.storegateway.vo;

import lombok.Data;

/** PC 固定位置绑定搜索行：已占用设备仍返回，但不允许选中；跨门店位置需权限过滤。 */
@Data
public class StoreGatewayCandidateRespVO {
    private Long id;
    private String deviceMac;
    private String deviceName;
    private String productName;
    private String deviceSn;
    private String hardwareVersion;
    private Integer onlineStatus;
    /** WIFI / BLE / UNKNOWN，依据设备表硬件版本及 GatewaySubTypeEnum 映射。 */
    private String subType;
    /** 是否允许提交绑定，后端绑定接口仍需在设备行锁内复查。 */
    private Boolean bindable;
    /** AVAILABLE / POSITION / ROOM / OCCUPIED / CONFLICT / INVALID */
    private String bindStatus;
    /** 当前归属的人类可读描述（无原门店权限时不透露名称、房号、ID）。 */
    private String bindingDescription;
    /** 业务说明，始终向用户解释不可绑定原因。 */
    private String bindHint;
}
