package com.nexloko.lkl.module.hotel.controller.admin.brand.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/** 门店管理中的品牌下拉只返回必要的安全字段。 */
@Data
@Schema(description = "管理后台 - 品牌下拉选择项")
public class BrandSimpleRespVO {

    @Schema(description = "品牌ID")
    private Integer id;

    @Schema(description = "品牌名称")
    private String name;

    @Schema(description = "品牌状态（0=正常，1=停用）")
    private Integer status;
}
