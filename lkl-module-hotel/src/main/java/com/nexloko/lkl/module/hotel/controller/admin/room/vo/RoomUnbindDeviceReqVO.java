package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 房间解绑设备 Request VO")
@Data
public class RoomUnbindDeviceReqVO {

    @Schema(description = "房间ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1175")
    @NotNull(message = "房间ID不能为空")
    private Long id;

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "35")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "绑定关系ID（精确解绑指定绑定记录）", example = "1001")
    private Long bindId;
}