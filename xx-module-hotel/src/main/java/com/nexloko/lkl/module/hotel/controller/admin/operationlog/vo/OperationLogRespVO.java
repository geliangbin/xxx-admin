package com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理后台 - 入住订单操作日志 Response VO")
@Data
@ExcelIgnoreUnannotated
public class OperationLogRespVO {

    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "19954")
    @ExcelProperty("主键ID")
    private Long id;

    @Schema(description = "关联订单ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "23848")
    @ExcelProperty("关联订单ID")
    private Long orderId;

    @Schema(description = "操作人ID", example = "20228")
    @ExcelProperty("操作人ID")
    private Long operatorId;

    @Schema(description = "操作人姓名", example = "王五")
    @ExcelProperty("操作人姓名")
    private String operatorName;

    @Schema(description = "操作类型编码", requiredMode = Schema.RequiredMode.REQUIRED, example = "CHECK_IN")
    @ExcelProperty("操作类型编码")
    private String operationType;

    @Schema(description = "操作类型名称", example = "办理入住")
    @ExcelProperty("操作类型")
    private String operationTypeName;

    @Schema(description = "操作类型分组", example = "订单")
    private String operationTypeCategory;

    @Schema(description = "前端标签类型", example = "success")
    private String operationTypeTagType;

    @Schema(description = "操作描述（含关键信息）", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("操作描述（含关键信息）")
    private String operationDesc;

    @Schema(description = "业务快照（可选）")
    @ExcelProperty("业务快照（可选）")
    private String businessData;

    @Schema(description = "创建时间")
    @ExcelProperty("创建时间")
    private LocalDateTime createTime;

    @Schema(description = "关联的服务申请ID", example = "14035")
    @ExcelProperty("关联的服务申请ID")
    private Long requestId;

    @Schema(description = "审批状态：1=通过，2=拒绝（仅用于申请类操作）", example = "2")
    @ExcelProperty("审批状态：1=通过，2=拒绝（仅用于申请类操作）")
    private Integer approvalStatus;


    @Schema(description = "门店ID", example = "1")
    private Long storeId;

    private String creator;

    @Schema(description = "业务时间明细，例如原退房时间、新退房时间、退房时间、离店时间")
    private List<BusinessTimeItemRespVO> businessTimeItems;

    @Schema(description = "业务时间明细项")
    @Data
    public static class BusinessTimeItemRespVO {
        @Schema(description = "时间名称", example = "退房时间")
        private String label;

        @Schema(description = "时间值", example = "2026-07-15 18:30:03")
        private String value;
    }
}
