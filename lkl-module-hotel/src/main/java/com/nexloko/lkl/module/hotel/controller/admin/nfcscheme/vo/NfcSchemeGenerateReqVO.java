package com.nexloko.lkl.module.hotel.controller.admin.nfcscheme.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.Size;
import java.util.List;

@Schema(description = "管理后台 - NFC标签调起小程序 Scheme 生成 Request VO")
@Data
public class NfcSchemeGenerateReqVO {

    @Schema(description = "微信硬件设备 model_id，不传时使用 wx.nfc-miniapp.model-id", example = "eA3yaIfCIXCFnACCp_ojUQ")
    @Size(max = 128, message = "modelId长度不能超过128个字符")
    private String modelId;

    @Schema(description = "编码模式：MODEL=一型一码，同型号共用一个Scheme；DEVICE=一机一码，按SN生成", example = "MODEL")
    @Size(max = 16, message = "codeMode长度不能超过16个字符")
    private String codeMode;

    @Schema(description = "NFC标签SN。只有一机一码 DEVICE 模式才使用；一型一码 MODEL 模式会自动忽略", example = "04AABBCCDDEE")
    @Size(max = 128, message = "sn长度不能超过128个字符")
    private String sn;

    @Schema(description = "进入的小程序页面路径，不要携带query；一型一码默认 pages/main/main", example = "pages/main/main")
    @Size(max = 255, message = "path长度不能超过255个字符")
    private String path;

    @Schema(description = "原始query。DEVICE模式传了该字段时优先使用；MODEL模式会自动使用固定首页query，避免生成成一机一码", example = "entry=nfc&target=main")
    @Size(max = 1024, message = "query长度不能超过1024个字符")
    private String query;

    @Schema(description = "目标环境：release/trial/develop，不传默认 release", example = "release")
    @Size(max = 16, message = "envVersion长度不能超过16个字符")
    private String envVersion;

    @Schema(description = "目标业务：main/lock/wifi/coupon/service/card；一型一码固定为main", example = "main")
    @Size(max = 64, message = "target长度不能超过64个字符")
    private String target;

    @Schema(description = "门店ID。MODEL模式会忽略，避免同型号设备生成不同Scheme", example = "47")
    private Long storeId;

    @Schema(description = "房间ID。MODEL模式会忽略，避免同型号设备生成不同Scheme", example = "1001")
    private Long roomId;

    @Schema(description = "订单ID。MODEL模式会忽略，避免同型号设备生成不同Scheme", example = "388")
    private Long orderId;

    @Schema(description = "设备ID/MAC。MODEL模式会忽略，避免同型号设备生成不同Scheme", example = "AABBCCDDEEFF")
    @Size(max = 128, message = "deviceId长度不能超过128个字符")
    private String deviceId;

    @Schema(description = "业务标签ID/自定义标签编号。MODEL模式会忽略，避免同型号设备生成不同Scheme", example = "room-47-1001")
    @Size(max = 128, message = "tagId长度不能超过128个字符")
    private String tagId;

    /**
     * 适配B端小程序匹配
     */
    private List<String> snList;
}
