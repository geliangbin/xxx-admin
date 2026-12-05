package com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Schema(description = "管理后台 - 入住订单操作类型 Response VO")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OperationTypeRespVO {

    @Schema(description = "操作类型编码", example = "CHECK_IN")
    private String code;

    @Schema(description = "操作类型名称", example = "办理入住")
    private String name;

    @Schema(description = "操作类型分组", example = "订单")
    private String category;

    @Schema(description = "前端标签类型", example = "success")
    private String tagType;

    @Schema(description = "排序值", example = "20")
    private Integer sort;
}
