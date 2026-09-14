package com.nexloko.lkl.module.erp.controller.admin.product.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

@Schema(description = "管理后台 - ERP 设备创建/修改 Request VO")
@Data
public class ErpProductSaveReqVO {

    @Schema(description = "设备编号", example = "1")
    private Long id;

    @Schema(description = "设备名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "智能门锁")
    @NotBlank(message = "设备名称不能为空")
    private String name;

    @Schema(description = "MAC地址", example = "00:1A:2B:3C:4D:5E")
    private String mac;

    @Schema(description = "设备分类编号", example = "1")
    private Long categoryId;

    @Schema(description = "采购价", example = "500")
    private BigDecimal purchasePrice;

    @Schema(description = "销售价", example = "800")
    private BigDecimal salePrice;

    @Schema(description = "状态", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "状态不能为空")
    private Integer status;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

}