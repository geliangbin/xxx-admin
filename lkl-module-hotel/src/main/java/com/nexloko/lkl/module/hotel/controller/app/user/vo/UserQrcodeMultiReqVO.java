package com.nexloko.lkl.module.hotel.controller.app.user.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import java.util.List;

@Schema(description = "B端小程序 - 多门店用户二维码 Request VO")
@Data
public class UserQrcodeMultiReqVO {

    @Schema(description = "门店ID列表", requiredMode = Schema.RequiredMode.REQUIRED, example = "[53, 54]")
    @NotEmpty(message = "门店ID列表不能为空")
    private List<Long> storeIds;

    @Schema(description = "角色标识", requiredMode = Schema.RequiredMode.REQUIRED, example = "store_admin")
    @NotBlank(message = "角色标识不能为空")
    private String role;

    @Schema(description = "小程序版本环境: release-正式版, trial-体验版, developer-开发版", example = "release")
    private String envVersion;
}