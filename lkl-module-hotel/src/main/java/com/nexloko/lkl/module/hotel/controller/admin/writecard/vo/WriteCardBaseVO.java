package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 酒店写卡器 Base VO
 */
@Data
public class WriteCardBaseVO {

    @Schema(description = "酒店/门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "酒店/门店ID不能为空")
    private Long storeId;

    @Schema(description = "发卡器 MAC 地址", requiredMode = Schema.RequiredMode.REQUIRED, example = "A1B2C3D4E5F6")
    @NotBlank(message = "发卡器 MAC 地址不能为空")
    private String deviceMac;

    @Schema(description = "硬件版本", example = "V1.0")
    private String hardwareVersion;

    @Schema(description = "软件版本", example = "V2.0")
    private String softwareVersion;

}