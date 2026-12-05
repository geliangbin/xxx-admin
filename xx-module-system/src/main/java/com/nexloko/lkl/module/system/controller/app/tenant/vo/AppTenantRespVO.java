package com.nexloko.lkl.module.system.controller.app.tenant.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "用户 App - 物业 Response VO")
@Data
public class AppTenantRespVO {

    @Schema(description = "物业编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long id;

    @Schema(description = "物业名", requiredMode = Schema.RequiredMode.REQUIRED, example = "耐客斯")
    private String name;

}
