package com.nexloko.lkl.module.openapi.controller.open.card.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "第三方API - 发卡器信息响应")
@Data
public class CardReaderInfoRespVO {

    @Schema(description = "发卡器ID")
    private Long id;

    @Schema(description = "发卡器MAC地址")
    private String deviceMac;

    @Schema(description = "硬件版本")
    private String hardwareVersion;

    @Schema(description = "软件版本")
    private String softwareVersion;

    @Schema(description = "更新时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;

}