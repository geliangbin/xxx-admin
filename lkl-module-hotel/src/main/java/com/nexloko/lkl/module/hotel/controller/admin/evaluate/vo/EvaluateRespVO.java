package com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;
import cn.idev.excel.annotation.*;

@Schema(description = "管理后台 - 酒店评价 Response VO")
@Data
@ExcelIgnoreUnannotated
public class EvaluateRespVO {

    @Schema(description = "序号", requiredMode = Schema.RequiredMode.REQUIRED, example = "20628")
    @ExcelProperty("序号")
    private Long id;

    @Schema(description = "酒店id", example = "1609")
    @ExcelProperty("酒店id")
    private Long storeId;

    @Schema(description = "酒店", example = "20613")
    @ExcelProperty("酒店")
    private Long orderId;

    @Schema(description = "房间id", example = "27895")
    @ExcelProperty("房间id")
    private Long roomId;

    @Schema(description = "提交人手机号码")
    @ExcelProperty("提交人手机号码")
    private String submitPhone;

    @Schema(description = "头像")
    @ExcelProperty("头像")
    private String image;

    @Schema(description = "名称", example = "李四")
    @ExcelProperty("名称")
    private String name;

    @Schema(description = "评价内容")
    @ExcelProperty("评价内容")
    private String content;

    @Schema(description = "是否评价（1=是）", example = "1")
    @ExcelProperty("是否评价（1=是）")
    private Boolean status;

    @Schema(description = "评分（1-5）")
    @ExcelProperty("评分（1-5）")
    private Integer score;

    @Schema(description = "评价时间")
    @ExcelProperty("评价时间")
    private LocalDateTime createTime;

    @Schema(description = "更新人")
    @ExcelProperty("更新人")
    private String updateBy;

}
