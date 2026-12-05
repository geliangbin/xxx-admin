package com.nexloko.lkl.module.hotel.controller.admin.orderguest.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import javax.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

@Schema(description = "管理后台 - 入住单-客人关联新增/修改 Request VO")
@Data
public class OrderGuestSaveReqVO {

    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "9111")
    private Long id;

    @Schema(description = "入住单ID，关联 h_live_order.id", requiredMode = Schema.RequiredMode.REQUIRED, example = "24395")
    @NotNull(message = "入住单ID，关联 h_live_order.id不能为空")
    private Long orderId;

    @Schema(description = "客人ID，关联 h_guests.id", requiredMode = Schema.RequiredMode.REQUIRED, example = "18534")
    @NotNull(message = "客人ID，关联 h_guests.id不能为空")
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