package com.nexloko.lkl.module.hotel.controller.admin.alert.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;

@Schema(description = "管理后台 - 模拟微信服务号扫码 Request VO")
@Data
public class WxMockScanReqVO {

    @Schema(description = "微信服务号 openid", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "openid 不能为空")
    private String openid;

    @Schema(description = "二维码 sceneStr，支持原始 scene 或 qrscene_xxx", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "sceneStr 不能为空")
    private String sceneStr;
}
