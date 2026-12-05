package com.nexloko.lkl.module.openapi.controller.open.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;

@Schema(description = "删除楼层请求")
@Data
public class DeleteFloorReqVO {

    @Schema(description = "楼层ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "楼层ID不能为空")
    private Long floorId;

    @Schema(description = "门店ID（AOP自动注入）", example = "31")
    private Long storeId;
}