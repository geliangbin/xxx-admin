package com.nexloko.lkl.module.openapi.controller.open.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;

@Schema(description = "删除房型请求")
@Data
public class DeleteRoomTypeReqVO {

    @Schema(description = "房型ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "房型ID不能为空")
    private Long roomTypeId;

    @Schema(description = "门店ID（AOP自动注入）", example = "31")
    private Long storeId;
}