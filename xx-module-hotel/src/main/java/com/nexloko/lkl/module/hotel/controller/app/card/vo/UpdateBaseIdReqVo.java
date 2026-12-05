package com.nexloko.lkl.module.hotel.controller.app.card.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Schema(description = "企业端 - 更新基准ID Request VO")
@Data
public class UpdateBaseIdReqVo {

    @Schema(description = "门店ID", required = true)
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "通卡类型：floor-楼层卡, building-楼栋卡, all-全通卡", required = true)
    @NotBlank(message = "通卡类型不能为空")
    private String cardType;
}