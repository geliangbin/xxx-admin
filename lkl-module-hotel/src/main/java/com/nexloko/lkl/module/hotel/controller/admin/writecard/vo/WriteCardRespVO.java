package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 酒店写卡器 Response VO")
@Data
@ExcelIgnoreUnannotated
public class WriteCardRespVO {

    @Schema(description = "序号", requiredMode = Schema.RequiredMode.REQUIRED, example = "19467")
    @ExcelProperty("序号")
    private Long id;

    @Schema(description = "酒店id", example = "21755")
    @ExcelProperty("酒店id")
    private Long storeId;

    @Schema(description = "发卡器mac")
    @ExcelProperty("发卡器mac")
    private String deviceMac;

    @Schema(description = "硬件版本")
    @ExcelProperty("硬件版本")
    private String hardwareVersion;

    @Schema(description = "软件版本")
    @ExcelProperty("软件版本")
    private String softwareVersion;

    @Schema(description = "更新时间", example = "2026-03-26 17:33:35")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;
}