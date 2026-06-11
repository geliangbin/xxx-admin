package com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import javax.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

@Schema(description = "管理后台 - 房间设备当前绑定新增/修改 Request VO")
@Data
public class RoomDeviceBindSaveReqVO {

    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "3570")
    private Long id;

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "18276")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "房间ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "27088")
    @NotNull(message = "房间ID不能为空")
    private Long roomId;

    @Schema(description = "楼栋ID", example = "32586")
    private Long buildId;

    @Schema(description = "楼层ID", example = "31574")
    private Long floorId;

    @Schema(description = "设备管理表ID，对应 h_device.id", requiredMode = Schema.RequiredMode.REQUIRED, example = "18504")
    @NotNull(message = "设备管理表ID，对应 h_device.id不能为空")
    private Long deviceId;

    @Schema(description = "设备MAC", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "设备MAC不能为空")
    private String deviceMac;

    @Schema(description = "设备SN")
    private String deviceSn;

    @Schema(description = "设备类型：1门锁，2干接点模块，3门锁模块，4取电开关，5蓝牙485模块，6发卡器，7网关，8梯禁，9门禁，99未知", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    @NotNull(message = "设备类型：1门锁，2干接点模块，3门锁模块，4取电开关，5蓝牙485模块，6发卡器，7网关，8梯禁，9门禁，99未知不能为空")
    private Integer deviceType;

    @Schema(description = "产品名称", example = "李四")
    private String productName;

    @Schema(description = "绑定角色：MASTER_LOCK主门锁，POWER_SWITCH取电开关，GATEWAY网关，ACCESS_CONTROL门禁，ELEVATOR梯禁，BLE_485蓝牙485模块，DRY_CONTACT干接点模块，DOOR_LOCK_MODULE门锁模块，OTHER其他", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "绑定角色：MASTER_LOCK主门锁，POWER_SWITCH取电开关，GATEWAY网关，ACCESS_CONTROL门禁，ELEVATOR梯禁，BLE_485蓝牙485模块，DRY_CONTACT干接点模块，DOOR_LOCK_MODULE门锁模块，OTHER其他不能为空")
    private String bindRole;

    @Schema(description = "同角色设备序号，例如取电开关1、取电开关2", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "同角色设备序号，例如取电开关1、取电开关2不能为空")
    private Integer positionNo;

    @Schema(description = "是否主设备：0否，1是", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "是否主设备：0否，1是不能为空")
    private Integer primaryFlag;

    @Schema(description = "绑定时间", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "绑定时间不能为空")
    private LocalDateTime bindTime;

    @Schema(description = "操作人ID", example = "31339")
    private Long operatorId;

    @Schema(description = "操作人名称", example = "王五")
    private String operatorName;

    @Schema(description = "操作人手机号")
    private String operatorPhone;

    @Schema(description = "备注", example = "你说的对")
    private String remark;

    @Schema(description = "未删除状态下的设备ID，用于唯一索引", example = "14479")
    private Long activeDeviceId;

    @Schema(description = "未删除状态下的设备MAC，用于唯一索引")
    private String activeDeviceMac;

    @Schema(description = "未删除状态下的房间ID，用于唯一索引", example = "22792")
    private Long activeRoomId;

    @Schema(description = "未删除状态下的绑定角色，用于唯一索引")
    private String activeBindRole;

    @Schema(description = "未删除状态下的角色序号，用于唯一索引")
    private Integer activePositionNo;

}