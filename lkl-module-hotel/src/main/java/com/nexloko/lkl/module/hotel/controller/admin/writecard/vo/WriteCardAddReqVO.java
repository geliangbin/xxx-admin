package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import java.io.Serializable;

/**
 * 管理后台 - 添加写卡器请求 VO
 */
@Data
@Schema(description = "管理后台 - 添加写卡器请求 VO")
public class WriteCardAddReqVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "酒店ID", example = "1")
    private Long storeId;

    @Schema(description = "发卡器MAC", requiredMode = Schema.RequiredMode.REQUIRED, example = "A1:B2:C3:D4:E5:F6")
    @NotBlank(message = "写卡器设备MAC不能为空")
    private String deviceMac;

    @Schema(description = "硬件版本", example = "V1.0")
    private String hardwareVersion;

    @Schema(description = "软件版本", example = "V2.0")
    private String softwareVersion;

}