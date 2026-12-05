package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 房间绑定设备 Request VO")
@Data
public class RoomBindDeviceReqVO {

    @Schema(description = "房间ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1175")
    @NotNull(message = "房间ID不能为空")
    private Long id;

    @Schema(description = "兼容新字段：房间ID", example = "1175")
    private Long roomId;

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "35")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "设备ID / 门锁ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "LOCK001")
    @NotBlank(message = "设备ID不能为空")
    private String deviceId;

    @Schema(description = "兼容新字段：设备MAC", example = "DDA5523641E3")
    private String deviceMac;

    @Schema(description = "是否允许换绑：true 时先解除原房间绑定，再绑定到当前房间", example = "true")
    private Boolean forceRebind;

    @Schema(description = "备注", example = "房间管理换绑主门锁")
    private String remark;

    @Schema(description = "绑定类型")
    private String bindRole;
}