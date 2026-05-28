package com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo;

import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 入住订单操作日志新增/修改 Request VO")
@Data
public class OperationLogSaveReqVO extends BaseDO {

    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "19954")
    private Long id;

    @Schema(description = "关联订单ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "23848")
    @NotNull(message = "关联订单ID不能为空")
    private Long orderId;

    @Schema(description = "操作人ID", example = "20228")
    private Long operatorId;

    @Schema(description = "操作人姓名", example = "王五")
    private String operatorName;

    @Schema(description = "操作类型: CREATE/ADD_GUEST/TRANSFER/EXTEND/CHECKOUT", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotEmpty(message = "操作类型: CREATE/ADD_GUEST/TRANSFER/EXTEND/CHECKOUT不能为空")
    private String operationType;

    @Schema(description = "操作描述（含关键信息）", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "操作描述（含关键信息）不能为空")
    private String operationDesc;

    @Schema(description = "业务快照（可选）")
    private String businessData;

    @Schema(description = "关联的服务申请ID", example = "14035")
    private Long requestId;

    @Schema(description = "审批状态：1=通过，2=拒绝（仅用于申请类操作）", example = "2")
    private Integer approvalStatus;

    @Schema(description = "门店ID", example = "1")
    private Long storeId;



}