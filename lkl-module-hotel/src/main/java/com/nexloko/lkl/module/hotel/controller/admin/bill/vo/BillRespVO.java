package com.nexloko.lkl.module.hotel.controller.admin.bill.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;
import cn.idev.excel.annotation.*;

@Schema(description = "管理后台 - 酒店发票管理 Response VO")
@Data
@ExcelIgnoreUnannotated
public class BillRespVO {

    @Schema(description = "序号", requiredMode = Schema.RequiredMode.REQUIRED, example = "132")
    @ExcelProperty("序号")
    private Long id;

    @Schema(description = "门店ID", example = "13197")
    @ExcelProperty("门店ID")
    private Long storeId;

    @Schema(description = "处理部门ID，一般为财务部", example = "9581")
    @ExcelProperty("处理部门ID，一般为财务部")
    private Long deptId;

    @Schema(description = "用户手机号码")
    @ExcelProperty("用户手机号码")
    private String phone;

    @Schema(description = "发票类型", example = "2")
    @ExcelProperty("发票类型")
    private String type;

    @Schema(description = "接收邮箱")
    @ExcelProperty("接收邮箱")
    private String mail;

    @Schema(description = "发票格式")
    @ExcelProperty("发票格式")
    private String format;

    @Schema(description = "公司id", example = "14905")
    @ExcelProperty("公司id")
    private Long companyId;

    @Schema(description = "备注", example = "随便")
    @ExcelProperty("备注")
    private String remark;

    @Schema(description = "状态（0=申请中，1=已开发票）", example = "1")
    @ExcelProperty("状态（0=申请中，1=已开发票）")
    private Boolean status;

    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("创建时间")
    private LocalDateTime createTime;

}
