package com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;

@Data
@Schema(description = "管理后台 - 入住单换房 Request VO")
public class LiveOrderChangeRoomReqVO {

    @Schema(description = "原入住单ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1001")
    @NotNull(message = "原入住单ID不能为空")
    private Long oldOrderId;

    @Schema(description = "新房间ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "2001")
    @NotNull(message = "新房间ID不能为空")
    private Long newRoomId;

    @Schema(description = "工单ID", example = "3001")
    private Long workOrderId;

    @Schema(description = "聊天记录ID", example = "4001")
    private Long chatId;

    @NotNull(message = "门店Id不能为空")
    @Schema(description = "门店Id",example = "36")
    private Long storeId;

}