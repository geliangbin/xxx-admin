package com.nexloko.lkl.module.openapi.controller.open.card.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "第三方API - 获取发卡器列表请求")
@Data
public class CardReaderListReqVO {

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "31")
    private Long storeId;

}