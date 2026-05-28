package com.nexloko.lkl.module.hotel.controller.admin.advertise.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 广告管理删除 Request VO")
@Data
public class AdvertiseDeleteReqVO {

    @Schema(description = "广告 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "47")
    @NotNull(message = "广告 ID 不能为空")
    private Long id;

    @Schema(description = "酒店 / 门店 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "32")
    @NotNull(message = "门店 ID 不能为空")
    private Long storeId;

}