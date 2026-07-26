package com.nexloko.lkl.module.hotel.controller.admin.nfcscheme.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理后台 - NFC标签调起小程序 Scheme 生成 Response VO")
@Data
public class NfcSchemeGenerateRespVO {

    @Schema(description = "微信返回的 NFC URL Scheme", example = "weixin://dl/business/?t=xxx")
    private String openlink;

    @Schema(description = "微信返回错误码，0表示成功", example = "0")
    private Integer errcode;

    @Schema(description = "微信返回错误信息", example = "ok")
    private String errmsg;

    @Schema(description = "本次使用的 model_id")
    private String modelId;

    @Schema(description = "编码模式：MODEL=一型一码，DEVICE=一机一码")
    private String codeMode;

    @Schema(description = "本次使用的 NFC SN；MODEL模式为空")
    private String sn;

    @Schema(description = "本次使用的小程序页面路径")
    private String path;

    @Schema(description = "本次使用的小程序query")
    private String query;

    @Schema(description = "本次使用的小程序环境")
    private String envVersion;

    @Schema(description = "可直接写入NFC标签的内容")
    private String tagContent;

    @Schema(description = "业务作用域说明")
    private String businessScope;

    @Schema(description = "写入说明")
    private String writeTip;
}
