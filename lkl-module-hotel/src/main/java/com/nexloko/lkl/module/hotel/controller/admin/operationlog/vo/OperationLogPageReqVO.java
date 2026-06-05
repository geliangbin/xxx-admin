package com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 入住订单操作日志分页 Request VO")
@Data
@EqualsAndHashCode(callSuper = true)
public class OperationLogPageReqVO extends PageParam  {

    @Schema(description = "订单ID", example = "1")
    private Long orderId;

    @Schema(description = "操作人ID", example = "1")
    private Long operatorId;

    @Schema(description = "操作人姓名", example = "张三")
    private String operatorName;

    @Schema(description = "操作类型", example = "CHECK_IN")
    private String operationType;

    @Schema(description = "操作描述")
    private String operationDesc;

    @Schema(description = "业务快照")
    private String businessData;

    @Schema(description = "关联申请ID", example = "1")
    private Long requestId;

    @Schema(description = "审批状态", example = "1")
    private Integer approvalStatus;

    // ===== 下面是联表查询字段 =====

    @Schema(description = "门店ID", example = "1")
    private Long storeId;

    @Schema(description = "订单编号", example = "L202603200001")
    private String orderCode;

    @Schema(description = "房间ID", example = "1")
    private Long roomId;

    @Schema(description = "房间号", example = "8801")
    private String nickNum;

    @Schema(description = "开始时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime beginTime;

    @Schema(description = "结束时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime endTime;

    @Schema(description = "创建者")
    private String creator;

    @Schema(description = "更新者")
    private String updater;

}