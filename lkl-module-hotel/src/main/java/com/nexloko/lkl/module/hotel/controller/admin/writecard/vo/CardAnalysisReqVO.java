package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;


/**
 * 卡片分析请求 VO
 */
@Schema(description = "管理后台 - 卡片分析 Request VO")
@Data
public class CardAnalysisReqVO {


    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "36")
    @NotNull(message = "请选择门店")
    private Long storeId;

    @Schema(description = "卡号", requiredMode = Schema.RequiredMode.REQUIRED, example = "123456")
    @NotBlank(message = "卡号不能为空")
    private String cardNumber;

    @Schema(description = "门锁返回指令 cmd", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "cmd不能为空")
    private String cmd;

    @Schema(description = "卡片内容指令 cmd1", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "cmd1不能为空")
    private String cmd1;

}