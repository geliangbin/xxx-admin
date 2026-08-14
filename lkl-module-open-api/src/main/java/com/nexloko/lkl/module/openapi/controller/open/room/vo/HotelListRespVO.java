package com.nexloko.lkl.module.openapi.controller.open.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "第三方API - 门店列表响应")
@Data
public class HotelListRespVO {

    @Schema(description = "门店ID")
    private Long storeId;

    @Schema(description = "门店名称")
    private String storeName;

}