package com.nexloko.lkl.module.hotel.controller.admin.store.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.util.List;

@Schema(description = "管理后台 - 门店分配硬件产品 Request VO")
@Data
public class StoreProductAssignReqVO {

    @Schema(description = "门店 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "门店 ID 不能为空")
    private Long storeId;

    @Schema(description = "产品 ID 列表（全量替换，空列表表示清空分配）")
    private List<Long> productIds;

}
