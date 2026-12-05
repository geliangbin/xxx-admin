package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.time.LocalDateTime;

@Schema(description = "管理后台 - 房间设备绑定统计中的房间明细 VO")
@Data
public class DeviceBindRoomRespVO {

    @Schema(description = "房间ID", example = "1")
    private Long roomId;

    @Schema(description = "楼栋名称", example = "1栋")
    private String buildName;

    @Schema(description = "楼层名称", example = "3楼")
    private String floorName;

    @Schema(description = "房间别名", example = "301房")
    private String roomNickNum;

    @Schema(description = "房间号", example = "301")
    private String roomNum;

    @Schema(description = "房间启停状态：0停用 1启用", example = "1")
    private String roomStatus;

    @Schema(description = "已绑定设备MAC，多个用、分隔", example = "C51EFC2C8902")
    private String deviceMac;

    @Schema(description = "已绑定设备硬件版本，多个用、分隔；未知则空", example = "11")
    private String hardwareVersion;

    @Schema(description = "本行展示广播的主门锁 MAC")
    private String masterLockDeviceMac;

    @Schema(description = "当前主门锁版本、电量和最近广播时间，仅门锁类型返回")
    private LockBroadcastRespVO lockBroadcast;

    @Schema(description = "当前网关的唯一设备ID，仅设备类型7有值")
    private Long gatewayDeviceId;

    @Schema(description = "当前房间网关绑定ID，仅设备类型7有值")
    private Long gatewayBindId;

    @Schema(description = "当前房间网关绑定时间（数据库 LocalDateTime，北京时间）")
    private LocalDateTime gatewayBindTime;

    @Schema(description = "已确认的有效网关门锁数量（去重），仅设备类型7有值")
    private Integer gatewayLockCount;

    @Schema(description = "网关全部有效子设备拓扑条数，包含待确认与非门锁，用于解绑阻断")
    private Integer gatewayActiveChildCount;

    @Schema(description = "网关尚未完成的子设备业务指令条数；在途指令禁止解绑")
    private Integer gatewayPendingCommandCount;

    @Schema(description = "是否允许解除当前网关房间归属：必须无有效子设备拓扑及从属房间绑定")
    private Boolean gatewayRoomUnbindAllowed;
}
