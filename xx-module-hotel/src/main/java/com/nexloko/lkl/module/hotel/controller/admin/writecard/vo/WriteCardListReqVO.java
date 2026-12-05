package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;

/**
 * 管理后台 - 酒店写卡器列表 Request VO
 */
@Data
@Schema(description = "管理后台 - 酒店写卡器列表 Request VO")
public class WriteCardListReqVO {

    @Schema(description = "酒店ID", example = "1")
    private Long storeId;

    @Schema(description = "发卡器MAC", example = "00:11:22:33:44:55")
    private String deviceMac;

    @Schema(description = "硬件版本", example = "V1.0")
    private String hardwareVersion;

    @Schema(description = "软件版本", example = "V1.0")
    private String softwareVersion;

    @Schema(description = "更新时间")
    private Date updateTime;
}