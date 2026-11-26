package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 管理后台 - 制房卡真实写卡结果 Request VO
 *
 * <p>后端 /production 只生成写卡指令；本地发卡器是否真的写入成功，需要前端在调用本地
 * 写卡服务之后回传该接口。这样可以避免“本地写卡失败，但后台记录显示生效中”。</p>
 */
@Data
@Schema(description = "管理后台 - 制房卡真实写卡结果 Request VO")
public class ProductionCardWriteResultReqVO {

    @Schema(description = "本次制卡流水ID，由制卡接口返回。旧客户端可省略", example = "20001")
    private Long recordId;

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "36")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "入住单ID", example = "1001")
    private Long orderId;

    @Schema(description = "房间ID", example = "101")
    private Long roomId;

    @Schema(description = "卡号", requiredMode = Schema.RequiredMode.REQUIRED, example = "0000AABBCCDD")
    @NotBlank(message = "卡号不能为空")
    private String cardNumber;

    @Schema(description = "本地发卡器是否写卡成功", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
    @NotNull(message = "写卡结果不能为空")
    private Boolean success;

    @Schema(description = "失败原因。本地发卡器返回失败时填写", example = "校验密码失败")
    private String failReason;

    @Schema(description = "本地发卡器原始返回码", example = "-1")
    private String localCode;

    @Schema(description = "本地发卡器原始返回内容")
    private String localRaw;

    @Schema(description = "操作人名称（OpenAPI调用时传入，如：第三方API）")
    private String operatorName;
}
