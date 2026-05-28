package com.nexloko.lkl.module.hotel.controller.admin.guests.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import javax.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

@Schema(description = "管理后台 - 入住人（客人）新增/修改 Request VO")
@Data
public class GuestsSaveReqVO {

    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1243")
    private Long id;

    @Schema(description = "入住订单id", example = "10814")
    private Long orderId;

    @Schema(description = "姓名", example = "王五")
    private String name;

    @Schema(description = "手机号")
    private String phone;

    @Schema(description = "身份证或其他身份证明编号")
    private String idNumber;

    @Schema(description = "实际入住时间")
    private LocalDateTime liveInAt;

    @Schema(description = "实际离店时间")
    private LocalDateTime liveOutAt;

    @Schema(description = "客人状态：0=未到, 1=已入住, 2=已离店", example = "1")
    private Boolean status;

    @Schema(description = "是否主入住人（用于联系、账单等）")
    private Boolean isMain;

    @Schema(description = "删除标志（0代表存在 2代表删除）")
    private String delFlag;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "备注", example = "你猜")
    private String remark;

}