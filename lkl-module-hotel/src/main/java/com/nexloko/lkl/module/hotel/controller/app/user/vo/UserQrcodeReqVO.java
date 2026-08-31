package com.nexloko.lkl.module.hotel.controller.app.user.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Schema(description = "B端小程序 - 用户二维码 Request VO")
@Data
public class UserQrcodeReqVO {

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "53")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "角色标识", requiredMode = Schema.RequiredMode.REQUIRED, example = "store_admin")
    @NotBlank(message = "角色标识不能为空")
    private String role;

    @Schema(description = "小程序版本环境: release-正式版, trial-体验版, developer-开发版", example = "release")
    private String envVersion;

    @Schema(description = "门店名称", example = "测试门店")
    private String storeName;
}