package com.nexloko.lkl.module.hotel.controller.app.auth.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotEmpty;

@Schema(description = "小程序 - 微信授权登录 Request VO")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppAuthWeixinLoginReqVO {

    @Schema(description = "微信登录授权码", requiredMode = Schema.RequiredMode.REQUIRED, example = "xxx")
    @NotEmpty(message = "微信登录授权码不能为空")
    private String loginCode;

    @Schema(description = "手机号授权码", requiredMode = Schema.RequiredMode.REQUIRED, example = "xxx")
    @NotEmpty(message = "手机号授权码不能为空")
    private String phoneCode;

    @Schema(description = "加密数据", example = "xxx")
    private String encryptedData;

    @Schema(description = "初始向量", example = "xxx")
    private String iv;

    @Schema(description = "登录来源：manager-管理端；customer-客户端", example = "manager")
    private String source;

}