package com.nexloko.lkl.module.erp.controller.admin.product.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Schema(description = "管理后台 - ERP 设备 Response VO")
@Data
public class ErpProductRespVO {

    @Schema(description = "设备编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "设备名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "智能门锁")
    private String name;

    @Schema(description = "MAC地址", example = "00:1A:2B:3C:4D:5E")
    private String mac;

    @Schema(description = "设备分类编号", example = "1")
    private Long categoryId;

    @Schema(description = "设备分类名称", example = "门锁")
    private String categoryName;

    @Schema(description = "采购价", example = "500")
    private BigDecimal purchasePrice;

    @Schema(description = "销售价", example = "800")
    private BigDecimal salePrice;

    @Schema(description = "状态", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Integer status;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}