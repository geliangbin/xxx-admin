package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 网关绑定历史 Response VO。
 *
 * <p>一条记录对应 h_self_iot_gateway_topology 的一个完整绑定生命周期：
 * create_time/creator 表示绑定时间与绑定人；逻辑删除后的 update_time/updater
 * 表示解绑时间与解绑人。这样既能展示当前有效关系，也能展示已经解除的历史关系。</p>
 */
@Data
public class IotGatewayBindingHistoryRespVO {

    private Long topologyId;
    private Long storeId;
    private String storeName;

    private Long gatewayDeviceId;
    private Long gatewayBindId;
    private String gatewayName;
    private String gatewayMac;

    private Long childDeviceId;
    private Long childBindId;
    private String childDeviceName;
    private String childMac;
    private Integer childDeviceType;
    private String childProductName;

    private Long childRoomId;
    private String childRoomName;
    private String childRoomNum;
    private String childRoomNickNum;
    private String bindRole;
    private Integer positionNo;

    private String linkMode;
    private Integer slotNo;

    /** BOUND / UNBOUND。 */
    private String relationStatus;
    /** 仅当前有效拓扑有实时状态；历史已解绑不展示当下在线状态。 */
    private Integer gatewayOnlineStatus;
    private Integer childOnlineStatus;

    private LocalDateTime bindTime;
    private String bindOperator;
    private LocalDateTime unbindTime;
    private String unbindOperator;

    /** 供页面直接展示“绑定了什么”。 */
    private String bindContent;
    /** 供页面直接展示“解绑了什么”；当前仍有效时为空。 */
    private String unbindContent;
}
