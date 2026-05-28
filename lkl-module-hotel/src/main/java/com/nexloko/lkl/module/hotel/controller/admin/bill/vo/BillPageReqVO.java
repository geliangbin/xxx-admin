package com.nexloko.lkl.module.hotel.controller.admin.bill.vo;

import lombok.*;
import java.util.*;
import io.swagger.v3.oas.annotations.media.Schema;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 酒店发票管理分页 Request VO")
@Data
public class BillPageReqVO extends PageParam {

    @Schema(description = "门店ID", example = "13197")
    private Long storeId;

    @Schema(description = "处理部门ID，一般为财务部", example = "9581")
    private Long deptId;

    @Schema(description = "用户手机号码")
    private String phone;

    @Schema(description = "发票类型", example = "2")
    private String type;

    @Schema(description = "接收邮箱")
    private String mail;

    @Schema(description = "发票格式")
    private String format;

    @Schema(description = "公司id", example = "14905")
    private Long companyId;

    @Schema(description = "备注", example = "随便")
    private String remark;

    @Schema(description = "状态（0=申请中，1=已开发票）", example = "1")
    private Boolean status;

    @Schema(description = "创建时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}