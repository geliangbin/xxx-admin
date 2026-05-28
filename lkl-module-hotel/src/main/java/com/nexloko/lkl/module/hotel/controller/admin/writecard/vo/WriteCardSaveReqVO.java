package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.nexloko.lkl.framework.common.util.date.LocalDateTimeUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import java.util.Date;

/**
 * 管理后台 - 酒店写卡器新增/修改 Request VO
 */
@Data
@Schema(description = "管理后台 - 酒店写卡器新增/修改 Request VO")
public class WriteCardSaveReqVO {

    @Schema(description = "编号", example = "1024")
    private Long id;

    @Schema(description = "酒店ID", example = "1")
    private Long storeId;

    @Schema(description = "发卡器MAC", requiredMode = Schema.RequiredMode.REQUIRED, example = "00:11:22:33:44:55")
    @NotBlank(message = "发卡器MAC不能为空")
    private String deviceMac;

    @Schema(description = "硬件版本", example = "V1.0")
    private String hardwareVersion;

    @Schema(description = "软件版本", example = "V1.0")
    private String softwareVersion;

    @Schema(description = "更新时间")
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updateTime;
}