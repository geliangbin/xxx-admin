package com.nexloko.lkl.module.hotel.controller.admin.orderguest.vo;

import lombok.*;
import java.util.*;
import io.swagger.v3.oas.annotations.media.Schema;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 入住单-客人关联分页 Request VO")
@Data
public class OrderGuestPageReqVO extends PageParam {

    @Schema(description = "入住单ID，关联 h_live_order.id", example = "24395")
    private Long orderId;

    @Schema(description = "客人ID，关联 h_guests.id", example = "18534")
    private Long guestId;

    @Schema(description = "实际入住时间")
    private LocalDateTime liveInAt;

    @Schema(description = "实际离店时间")
    private LocalDateTime liveOutAt;

    @Schema(description = "客人状态：0=未到, 1=已入住, 2=已离店", example = "2")
    private Boolean status;

    @Schema(description = "是否主入住人（用于联系、账单等）")
    private Boolean isMain;

}