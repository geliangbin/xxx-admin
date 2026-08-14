package com.nexloko.lkl.module.openapi.controller.open.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;

@Schema(description = "第三方API - 房间信息请求")
@Data
public class RoomInfoReqVO {

    @Schema(description = "门店ID", required = false)
    private Long storeId;

    @Schema(description = "房间ID", required = true)
    @NotNull(message = "房间ID不能为空")
    private Long roomId;

}