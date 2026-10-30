package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 通卡（楼层卡、楼栋卡、全通卡）物理写入完成后的确认。
 * recordId 精确对应 /general 本次产生的流水，不能以“最新卡号”代替。
 */
@Data
@Schema(description = "管理后台 - 通卡物理写卡结果回传")
public class GeneralCardWriteResultReqVO {
    @NotNull(message = "制卡流水ID不能为空")
    private Long recordId;

    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @NotBlank(message = "卡号不能为空")
    private String cardNumber;

    @NotNull(message = "写卡结果不能为空")
    private Boolean success;

    private String failReason;
    private String localCode;
    private String localRaw;
}
