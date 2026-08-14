package com.nexloko.lkl.module.openapi.controller.open.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;

@Data
@Schema(description = "第三方API - 换房 Request VO")
public class ChangeRoomReqVO {

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "31")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "入住单ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "12345")
    @NotNull(message = "入住单ID不能为空")
    private Long orderId;

    @Schema(description = "原房间ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1001")
    @NotNull(message = "原房间ID不能为空")
    private Long oldRoomId;

    @Schema(description = "新房间ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1002")
    @NotNull(message = "新房间ID不能为空")
    private Long newRoomId;

}