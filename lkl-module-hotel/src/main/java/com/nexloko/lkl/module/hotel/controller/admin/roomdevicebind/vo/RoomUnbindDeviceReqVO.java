package com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 房间解绑设备 Request VO")
@Data
public class RoomUnbindDeviceReqVO {

    @Schema(description = "绑定关系ID")
    private Long bindId;

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "房间ID")
    private Long roomId;

    @Schema(description = "绑定角色")
    private String bindRole;

    @Schema(description = "同角色设备序号")
    private Integer positionNo = 1;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "类型")
    private Long deviceType;

    @Schema(description = "设备子类型", example = "BLE")
    private String subType;
}