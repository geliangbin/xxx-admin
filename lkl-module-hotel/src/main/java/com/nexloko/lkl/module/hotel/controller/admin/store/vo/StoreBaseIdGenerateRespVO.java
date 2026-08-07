package com.nexloko.lkl.module.hotel.controller.admin.store.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理后台 - 门店 baseId 生成 Response VO")
@Data
public class StoreBaseIdGenerateRespVO {

    @Schema(description = "门店ID", example = "47")
    private Long storeId;

    @Schema(description = "baseId 类型", example = "CUSTOMER")
    private String baseIdType;

    @Schema(description = "新生成的 baseId", example = "78ABCDEF")
    private String baseId;
}
