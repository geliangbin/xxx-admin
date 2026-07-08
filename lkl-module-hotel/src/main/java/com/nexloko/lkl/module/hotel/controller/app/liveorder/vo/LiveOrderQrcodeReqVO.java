package com.nexloko.lkl.module.hotel.controller.app.liveorder.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 入住单二维码 Request VO")
@Data
public class LiveOrderQrcodeReqVO {

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "36")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "入住单ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "198")
    @NotNull(message = "入住单ID不能为空")
    private Long orderId;

    @Schema(description = "二维码类型", example = "add_guest")
    private String type;


    @Schema(description = "小程序版本环境: release-正式版, trial-体验版, developer-开发版", example = "release")
    private String envVersion;
}