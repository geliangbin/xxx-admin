package com.nexloko.lkl.module.hotel.controller.app.user.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;

@Schema(description = "B端小程序 - 扫码添加用户(Token) Request VO")
@Data
public class UserScanAddTokenReqVO {

    @Schema(description = "二维码Token", requiredMode = Schema.RequiredMode.REQUIRED, example = "a1b2c3d4")
    @NotBlank(message = "Token不能为空")
    private String token;

    @Schema(description = "微信手机号授权code", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "授权code不能为空")
    private String phoneCode;
}