package com.nexloko.lkl.module.hotel.controller.admin.message.vo;

import lombok.*;
import java.util.*;
import io.swagger.v3.oas.annotations.media.Schema;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 消息列分页 Request VO")
@Data
public class MessagePageReqVO extends PageParam {

    @Schema(description = "申请表id", example = "8115")
    private Long requestId;

    @Schema(description = "酒店id", example = "21760")
    private Long storeId;

    @Schema(description = "入住订单id", example = "19211")
    private Long orderId;

    @Schema(description = "用户手机号")
    private String phone;

    @Schema(description = "标题")
    private String title;

    @Schema(description = "内容")
    private String content;

    @Schema(description = "时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

    @Schema(description = "类型（1=续住，2=预约清洁，3=换房，4=送物，5=开发票，6=退房）", example = "2")
    private Boolean type;

    @Schema(description = "状态（0=未读，1=已读）", example = "2")
    private Boolean status;

    private String targetRole;

}