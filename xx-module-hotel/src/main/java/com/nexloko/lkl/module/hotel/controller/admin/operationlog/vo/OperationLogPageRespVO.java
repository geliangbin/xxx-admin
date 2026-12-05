package com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理后台 - 入住订单操作日志分页 Response VO")
@Data
public class OperationLogPageRespVO {

    @Schema(description = "主键ID", example = "1")
    private Long id;

    @Schema(description = "门店ID", example = "1")
    private Long storeId;

    @Schema(description = "门店名称")
    private String storeName;

    @Schema(description = "订单ID", example = "1")
    private Long orderId;

    @Schema(description = "订单编号")
    private String orderCode;

    @Schema(description = "房间ID", example = "1")
    private Long roomId;

    @Schema(description = "房间号")
    private String nickNum;

    @Schema(description = "操作人ID", example = "1")
    private Long operatorId;

    @Schema(description = "操作人姓名")
    private String operatorName;

    @Schema(description = "操作类型编码")
    private String operationType;

    @Schema(description = "操作类型名称")
    private String operationTypeName;

    @Schema(description = "操作类型分组")
    private String operationTypeCategory;

    @Schema(description = "前端标签类型")
    private String operationTypeTagType;

    @Schema(description = "操作描述")
    private String operationDesc;

    @Schema(description = "业务快照")
    private String businessData;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "关联申请ID", example = "1")
    private Long requestId;

    @Schema(description = "审批状态", example = "1")
    private Integer approvalStatus;

    @Schema(description = "创建者")
    private String creator;

    @Schema(description = "更新者")
    private String updater;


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