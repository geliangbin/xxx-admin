package com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 绑定我方门店与翼数酒店 Request VO")
@Data
public class BeancommHotelBindReqVO {

    @Schema(description = "我方门店ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "翼数酒店ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "翼数酒店ID不能为空")
    private Long beancommHotelId;

    @Schema(description = "翼数酒店名称")
    private String beancommHotelName;
}
