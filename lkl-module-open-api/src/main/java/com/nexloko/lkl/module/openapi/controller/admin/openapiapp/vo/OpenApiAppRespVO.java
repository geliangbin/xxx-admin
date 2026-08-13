package com.nexloko.lkl.module.openapi.controller.admin.openapiapp.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 第三方应用 Response VO")
@Data
public class OpenApiAppRespVO {

    @Schema(description = "主键ID", example = "1")
    private Long id;

    @Schema(description = "门店ID", example = "1")
    private Long storeId;

    @Schema(description = "应用名称", example = "测试应用")
    private String appName;

    @Schema(description = "应用ID", example = "test_app_001")
    private String appId;

    @Schema(description = "应用密钥", example = "secret123")
    private String appSecret;

    @Schema(description = "状态（0-禁用 1-启用）", example = "1")
    private Integer status;

    @Schema(description = "接口权限范围", example = "basic")
    private String apiScope;

    @Schema(description = "IP白名单", example = "192.168.1.100,10.0.0.0/8")
    private String ipWhitelist;

    @Schema(description = "调用频率限制（次/分钟）", example = "100")
    private Integer rateLimit;

    @Schema(description = "过期时间")
    private LocalDateTime expireTime;

    @Schema(description = "备注", example = "用于测试环境")
    private String remark;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

}