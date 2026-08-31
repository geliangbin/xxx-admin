package com.nexloko.lkl.module.hotel.controller.app.user.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Schema(description = "B端小程序 - 扫码添加用户 Request VO")
@Data
public class UserScanAddReqVO {

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "53")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "角色标识", requiredMode = Schema.RequiredMode.REQUIRED, example = "store_admin")
    @NotBlank(message = "角色标识不能为空")
    private String role;

    @Schema(description = "微信手机号授权code", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "授权code不能为空")
    private String phoneCode;
}