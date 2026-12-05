package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

@Schema(description = "管理后台 - 酒店写卡器分页 Request VO")
@Data
public class WriteCardPageReqVO extends PageParam {

    @Schema(description = "酒店id", example = "1")
    private Long storeId;

    @Schema(description = "发卡器mac", example = "A1:B2:C3:D4")
    private String deviceMac;

    @Schema(description = "硬件版本", example = "V1.0.0")
    private String hardwareVersion;

    @Schema(description = "软件版本", example = "V2.0.0")
    private String softwareVersion;

    @Schema(description = "更新时间-按天查询", example = "2026-03-27")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate updateTime;
}