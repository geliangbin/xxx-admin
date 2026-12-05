package com.nexloko.lkl.module.hotel.controller.app.store.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "管理后台 - 门店简单信息 Response VO")
public class AppStoreSimpleRespVO {

    @Schema(description = "门店 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "门店名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "广州天河店")
    private String name;
}