package com.nexloko.lkl.module.hotel.controller.admin.roomextension.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;


/**
 * 完结续房申请 Request VO
 */
@Schema(description = "管理后台 - 完结续房申请 Request VO")
@Data
public class RoomExtensionApproveReqVO {

    @Schema(description = "续房申请ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1001")
    @NotNull(message = "续房申请ID不能为空")
    private Long requestId;

    @Schema(description = "聊天消息ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "2001")
    @NotNull(message = "聊天消息ID不能为空")
    private Long chatId;

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "36")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;
}