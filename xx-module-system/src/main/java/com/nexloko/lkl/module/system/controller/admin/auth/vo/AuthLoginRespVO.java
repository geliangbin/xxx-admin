package com.nexloko.lkl.module.system.controller.admin.auth.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 登录 Response VO")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuthLoginRespVO {

    @Schema(description = "用户编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long userId;

    @Schema(description = "访问令牌", requiredMode = Schema.RequiredMode.REQUIRED, example = "happy")
    private String accessToken;

    @Schema(description = "刷新令牌", requiredMode = Schema.RequiredMode.REQUIRED, example = "nice")
    private String refreshToken;

    @Schema(description = "过期时间", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime expiresTime;

    // ========== 登录平台识别结果 ==========

    @Schema(description = "平台类型：INTERNAL 内部平台；CLIENT 客户端平台", example = "INTERNAL")
    private String platformType;

    @Schema(description = "平台短名称，用于左上角展示", example = "内部平台")
    private String platformName;

    @Schema(description = "平台完整名称", example = "公司内部平台")
    private String platformLabel;

    @Schema(description = "登录后的默认首页路径", example = "/index")
    private String homePath;

    @Schema(description = "是否内部平台", example = "true")
    private Boolean internalPlatform;

    @Schema(description = "是否客户端平台", example = "false")
    private Boolean clientPlatform;

}
