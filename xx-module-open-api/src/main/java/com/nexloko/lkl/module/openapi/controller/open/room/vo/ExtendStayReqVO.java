package com.nexloko.lkl.module.openapi.controller.open.room.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.nexloko.lkl.framework.common.util.date.LocalDateTimeUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

@Data
@Schema(description = "第三方API - 续房 Request VO")
public class ExtendStayReqVO {

    @Schema(description = "门店ID",  example = "31")
    private Long storeId;

    @Schema(description = "入住单ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "12345")
    @NotNull(message = "入住单ID不能为空")
    private Long orderId;

    @Schema(description = "房间ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "12345")
    @NotNull(message = "房间ID不能为空")
    private Long roomId;

    @Schema(description = "续房后退房时间", example = "2026-08-15 12:00:00")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    @NotNull(message = "续房后退房时间不能为空")
    private LocalDateTime newLiveOutAt;

}