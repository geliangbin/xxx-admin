package com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理后台 - 翼数酒店简要信息")
@Data
public class BeancommHotelSimpleRespVO {

    @Schema(description = "翼数酒店ID")
    private Long hotelId;

    @Schema(description = "翼数酒店名称")
    private String hotelName;

    @Schema(description = "原始数据JSON，排查字段映射时使用")
    private String rawJson;
}
