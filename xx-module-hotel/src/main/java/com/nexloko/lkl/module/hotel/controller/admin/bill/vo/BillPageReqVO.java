package com.nexloko.lkl.module.hotel.controller.admin.bill.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 酒店发票分页 Request VO")
@Data
public class BillPageReqVO extends PageParam {

    @Schema(description = "门店 ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "门店 ID 不能为空")
    private Long storeId;

    @Schema(description = "处理部门 ID")
    private Long deptId;

    @Schema(description = "工单 ID")
    private Long requestId;

    @Schema(description = "订单 ID")
    private Long orderId;

    @Schema(description = "订单编号")
    private String orderCode;

    @Schema(description = "房间 ID")
    private Long roomId;

    @Schema(description = "房号/房间名称")
    private String roomKeyword;

    @Schema(description = "用户手机号码")
    private String phone;

    @Schema(description = "发票类型")
    private String type;

    @Schema(description = "接收邮箱")
    private String mail;

    @Schema(description = "发票格式")
    private String format;

    @Schema(description = "发票抬头名称")
    private String companyName;

    @Schema(description = "状态：0=申请中，1=已开具，2=已拒绝，3=已取消")
    private Integer status;

    @Schema(description = "邮件状态：0=未发送，1=已发送，2=发送失败")
    private Integer emailStatus;

    @Schema(description = "创建时间范围")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;
}
