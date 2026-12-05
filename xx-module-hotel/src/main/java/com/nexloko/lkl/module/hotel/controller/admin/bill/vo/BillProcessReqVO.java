package com.nexloko.lkl.module.hotel.controller.admin.bill.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;

/** 管理后台处理发票申请 Request VO。 */
@Schema(description = "管理后台 - 处理发票申请 Request VO")
@Data
public class BillProcessReqVO {

    @Schema(description = "发票记录 ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "发票记录 ID 不能为空")
    private Long id;

    @Schema(description = "门店 ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "门店 ID 不能为空")
    private Long storeId;

    @Schema(description = "处理状态：1=已开具，2=已拒绝", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "处理状态不能为空")
    private Integer status;

    @Schema(description = "发票文件地址；状态为已开具时必填")
    private String billFile;

    @Schema(description = "拒绝原因；状态为已拒绝时必填")
    private String rejectReason;

    @Schema(description = "处理完成后是否立即发送邮件")
    private Boolean sendEmail;
}
