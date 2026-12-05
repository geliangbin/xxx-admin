package com.nexloko.lkl.module.hotel.controller.admin.roomextension.vo;

import lombok.*;
import java.util.*;
import io.swagger.v3.oas.annotations.media.Schema;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 续房分页 Request VO")
@Data
public class RoomExtensionPageReqVO extends PageParam {

    @Schema(description = "类型（1=续住，2=预约清洁，3=换房，4=送物，5=开发票，6=退房）", example = "2")
    private Integer type;

    @Schema(description = "仅查询工单类型为空或不在1～6范围的历史记录")
    private Boolean otherOnly;

    @Schema(description = "酒店id", example = "14625")
    private Long storeId;

    @Schema(description = "入住订单id", example = "13453")
    private Long orderId;

    @Schema(description = "房间id", example = "24845")
    private Long roomId;

    @Schema(description = "提交人手机号码")
    private String submitPhone;

    @Schema(description = "入住时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] beginTime;

    @Schema(description = "结束入住时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] endTime;

    @Schema(description = "续住时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] extendStayTime;

    @Schema(description = "备注", example = "随便")
    private String remark;

    @Schema(description = "创建时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

    @Schema(description = "续住状态（0=待处理, 1=已通过, 2=已拒绝, 3=已取消）", example = "2")
    private Integer status;

    @Schema(description = "处理人")
    private String updateBy;

    @Schema(description = "原因", example = "不对")
    private String reason;

    @Schema(description = "存储各类型特有参数")
    private String arguments;

    @Schema(description = "发票id", example = "20823")
    private Long billId;

}