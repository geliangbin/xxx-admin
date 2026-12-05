package com.nexloko.lkl.module.hotel.controller.app.liveorder.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理后台 - 入住单二维码 Response VO")
@Data
public class LiveOrderQrcodeRespVO {

    @Schema(description = "二维码图片URL")
    private String qrcodeUrl;

    @Schema(description = "二维码内容")
    private String content;

    @Schema(description = "二维码图片Base64")
    private String qrcodeBase64;
}