package com.nexloko.lkl.module.hotel.controller.admin.bill.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.Email;
import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 酒店发票管理新增/修改 Request VO")
@Data
public class BillSaveReqVO {

    @Schema(description = "发票记录 ID；修改时必填", example = "132")
    private Long id;

    @Schema(description = "门店 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "13197")
    @NotNull(message = "门店 ID 不能为空")
    private Long storeId;

    @Schema(description = "处理部门 ID，一般为财务部", example = "9581")
    private Long deptId;

    @Schema(description = "用户手机号码")
    private String phone;

    @Schema(description = "发票类型，例如：企业单位、非企业单位、个人")
    private String type;

    @Schema(description = "接收邮箱")
    @Email(message = "接收邮箱格式不正确")
    private String mail;

    @Schema(description = "发票格式，例如：PDF、OFD、XML")
    private String format;

    @Schema(description = "公司/发票抬头 ID", example = "14905")
    private Long companyId;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "状态：0=申请中，1=已开发票，2=已拒绝，3=已取消", example = "1")
    private Integer status;

    @Schema(description = "发票文件地址；状态为已开发票时必填")
    private String billFile;

    @Schema(description = "邮件状态：0=未发送，1=已发送，2=发送失败", example = "0")
    private Integer emailStatus;

    @Schema(description = "拒绝原因；状态为已拒绝时必填")
    private String rejectReason;

    @Schema(description = "处理完成后是否立即发送邮件")
    private Boolean sendEmail;
}
