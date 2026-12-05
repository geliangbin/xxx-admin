package com.nexloko.lkl.module.hotel.controller.admin.roomextension.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 管理后台 - 拒绝续房申请 Request VO
 */
@Schema(description = "管理后台 - 拒绝续房申请 Request VO")
@Data
public class RoomExtensionRejectReqVO {

    @Schema(description = "续房申请ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1001")
    @NotNull(message = "续房申请ID不能为空")
    private Long requestId;

    @Schema(description = "聊天消息ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "2001")
    @NotNull(message = "聊天消息ID不能为空")
    private Long chatId;

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "36")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "拒绝原因", requiredMode = Schema.RequiredMode.REQUIRED, example = "当前房间已被预订，暂无法续房")
    @NotBlank(message = "拒绝原因不能为空")
    private String reason;
}