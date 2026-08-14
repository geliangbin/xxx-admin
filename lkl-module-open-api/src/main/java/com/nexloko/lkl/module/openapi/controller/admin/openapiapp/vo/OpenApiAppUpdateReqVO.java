package com.nexloko.lkl.module.openapi.controller.admin.openapiapp.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

@Schema(description = "管理后台 - 第三方应用更新 Request VO")
@Data
public class OpenApiAppUpdateReqVO {

    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "主键ID不能为空")
    private Long id;

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "应用名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "测试应用")
    @NotBlank(message = "应用名称不能为空")
    private String appName;

    @Schema(description = "接口权限范围（basic/premium/all）", requiredMode = Schema.RequiredMode.REQUIRED, example = "basic")
    @NotBlank(message = "权限范围不能为空")
    private String apiScope;

    @Schema(description = "IP白名单（逗号分隔）", example = "192.168.1.100,10.0.0.0/8")
    private String ipWhitelist;

    @Schema(description = "调用频率限制（次/分钟）", example = "100")
    @NotNull(message = "调用频率不能为空")
    private Integer rateLimit;

    @Schema(description = "过期时间", example = "2026-12-31 23:59:59")
    private LocalDateTime expireTime;

    @Schema(description = "备注", example = "用于测试环境")
    private String remark;

}