package com.nexloko.lkl.module.hotel.controller.admin.roomclean.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;
import cn.idev.excel.annotation.*;

@Schema(description = "管理后台 - 酒店房间打扫记录 Response VO")
@Data
@ExcelIgnoreUnannotated
public class RoomCleanRespVO {

    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "28083")
    @ExcelProperty("主键ID")
    private Long id;

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "16843")
    @ExcelProperty("门店ID")
    private Long storeId;

    @Schema(description = "房间ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "3686")
    @ExcelProperty("房间ID")
    private Long roomId;

    @Schema(description = "打扫状态 0:未知 1:未打扫 2:已打扫", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty("打扫状态 0:未知 1:未打扫 2:已打扫")
    private Integer status;

    @Schema(description = "删除标志（0代表存在 2代表删除）")
    @ExcelProperty("删除标志（0代表存在 2代表删除）")
    private String delFlag;

    @Schema(description = "创建者")
    @ExcelProperty("创建者")
    private String createBy;

    @Schema(description = "创时间")
    @ExcelProperty("创时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者")
    @ExcelProperty("更新者")
    private String updateBy;

    @Schema(description = "备注", example = "你猜")
    @ExcelProperty("备注")
    private String remark;

}