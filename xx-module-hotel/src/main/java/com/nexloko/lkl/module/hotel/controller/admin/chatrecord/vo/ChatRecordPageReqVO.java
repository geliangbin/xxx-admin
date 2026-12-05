package com.nexloko.lkl.module.hotel.controller.admin.chatrecord.vo;

import lombok.*;
import java.util.*;
import io.swagger.v3.oas.annotations.media.Schema;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 送物聊天记录分页 Request VO")
@Data
public class ChatRecordPageReqVO extends PageParam {

    @Schema(description = "申请表id", example = "25287")
    private Long requestId;

    @Schema(description = "酒店id", example = "29667")
    private Long storeId;

    @Schema(description = "入住订单id", example = "14947")
    private Long orderId;

    @Schema(description = "类型（0=前台发送，1=客户发送）", example = "2")
    private Boolean type;

    @Schema(description = "消息内容")
    private String text;

    @Schema(description = "创建人员(酒店前台人员)")
    private String creator;

    @Schema(description = "发送时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

    @Schema(description = "客户手机号")
    private String phone;

    @Schema(description = "回复人")
    private String updater;

    @Schema(description = "客服数组字符串")
    private String contentArr1;

    @Schema(description = "状态（0=未读，1=已读，2=已拒绝）", example = "2")
    private Boolean status;

    @Schema(description = "信息类型（0=文本聊天，1=工单，2=文件，3=图片）", example = "1")
    private Boolean messageType;

    @Schema(description = "存储各类型特有参数,比如postfix文件后缀/raw_Name原文件名/size文件大小")
    private String arguments;

}