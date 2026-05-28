package com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import javax.validation.constraints.*;

@Schema(description = "管理后台 - 酒店评价新增/修改 Request VO")
@Data
public class EvaluateSaveReqVO {

    @Schema(description = "序号", requiredMode = Schema.RequiredMode.REQUIRED, example = "20628")
    private Long id;

    @Schema(description = "酒店id", example = "1609")
    private Long storeId;

    @Schema(description = "酒店", example = "20613")
    private Long orderId;

    @Schema(description = "房间id", example = "27895")
    private Long roomId;

    @Schema(description = "提交人手机号码")
    private String submitPhone;

    @Schema(description = "头像")
    private String image;

    @Schema(description = "名称", example = "李四")
    private String name;

    @Schema(description = "评价内容")
    private String content;

    @Schema(description = "是否评价（1=是）", example = "1")
    private Boolean status;

    @Schema(description = "评分（1-5）")
    private Integer score;

    @Schema(description = "更新人")
    private String updateBy;

}