package com.nexloko.lkl.module.hotel.controller.admin.store.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;

@Schema(description = "管理后台 - 门店 baseId 生成 Request VO")
@Data
public class StoreBaseIdGenerateReqVO {

    @Schema(description = "门店ID；新增门店未保存时可不传，后台只生成不回写", example = "47")
    private Long storeId;

    @Schema(description = "baseId 类型：GENERAL 通卡、CUSTOMER 客户/房卡、FLOOR 楼层、BUILD 楼栋", requiredMode = Schema.RequiredMode.REQUIRED, example = "CUSTOMER")
    @NotBlank(message = "baseId类型不能为空")
    private String baseIdType;
}
