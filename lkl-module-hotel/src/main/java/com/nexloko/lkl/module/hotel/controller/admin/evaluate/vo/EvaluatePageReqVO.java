package com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 酒店评价分页 Request VO")
@Data
public class EvaluatePageReqVO extends PageParam {

    @Schema(description = "门店 ID", example = "1609")
    private Long storeId;

    @Schema(description = "订单 ID", example = "20613")
    private Long orderId;

    @Schema(description = "订单编号")
    private String orderCode;

    @Schema(description = "房间 ID", example = "27895")
    private Long roomId;

    @Schema(description = "房间号 / 房间名称关键字")
    private String roomKeyword;

    @Schema(description = "提交人手机号码")
    private String submitPhone;

    @Schema(description = "提交人名称", example = "李四")
    private String name;

    @Schema(description = "评价内容")
    private String content;

    @Schema(description = "是否评价（1=已评价，0=未评价/无效）", example = "1")
    private Integer status;

    @Schema(description = "评分（1-5）")
    private Integer score;

    @Schema(description = "最高评分（首页低分评价使用 2），可与时间筛选组合")
    private Integer scoreMax;

    @Schema(description = "评价开始时间", example = "2026-03-01 00:00:00")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime beginCreateTime;

    @Schema(description = "评价结束时间", example = "2026-03-31 23:59:59")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime endCreateTime;

    @Schema(description = "更新人")
    private String updateBy;
}
