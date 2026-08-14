package com.nexloko.lkl.module.openapi.controller.admin.openapiapp.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理后台 - 重置应用密钥 Response VO")
@Data
public class OpenApiAppResetSecretRespVO {

    @Schema(description = "应用ID", example = "test_app_001")
    private String appId;

    @Schema(description = "新的应用密钥", example = "new_secret_456")
    private String newAppSecret;

}