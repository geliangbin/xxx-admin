package com.nexloko.lkl.module.system.service.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 登录平台识别结果。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginPlatformRespDTO {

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
