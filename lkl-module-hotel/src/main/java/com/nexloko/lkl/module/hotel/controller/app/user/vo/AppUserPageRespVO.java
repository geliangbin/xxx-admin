package com.nexloko.lkl.module.hotel.controller.app.user.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "B端小程序 - 用户分页列表 Response VO")
@Data
public class AppUserPageRespVO {

    @Schema(description = "用户编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "用户账号", requiredMode = Schema.RequiredMode.REQUIRED, example = "lkl")
    private String username;

    @Schema(description = "用户昵称", requiredMode = Schema.RequiredMode.REQUIRED, example = "耐客斯")
    private String nickname;

    @Schema(description = "手机号码", example = "15601691300")
    private String mobile;

    @Schema(description = "角色标识", example = "store_admin")
    private String role;

    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;
}