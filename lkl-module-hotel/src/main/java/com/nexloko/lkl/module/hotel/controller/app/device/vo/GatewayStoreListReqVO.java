package com.nexloko.lkl.module.hotel.controller.app.device.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/** 小程序固定位置网关列表：按门店 + 网关子类型筛选。 */
@Schema(description = "APP端 - 固定位置网关列表查询请求")
@Data
public class GatewayStoreListReqVO {

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "门店ID不能为空")
    @Min(value = 1, message = "门店ID必须大于0")
    private Long storeId;

    @Schema(description = "网关子类型：BLE（蓝牙网关）、WIFI（WiFi网关），不区分大小写", requiredMode = Schema.RequiredMode.REQUIRED, example = "WIFI")
    @NotBlank(message = "网关子类型不能为空")
    private String subType;
}
