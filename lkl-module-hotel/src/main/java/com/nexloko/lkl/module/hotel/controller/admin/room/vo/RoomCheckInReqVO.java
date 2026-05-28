package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import java.time.LocalDateTime;

import com.nexloko.lkl.framework.common.util.date.LocalDateTimeUtils;

@Data
public class RoomCheckInReqVO {

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "房间ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "房间ID不能为空")
    private Long roomId;

    @Schema(description = "入住时间", example = "2026-04-18 09:44:04", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "入住时间不能为空")
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime liveInAt;

    @Schema(description = "退房时间", example = "2026-04-19 14:00:00", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "退房时间不能为空")
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime liveOutAt;

    @Schema(description = "入住人姓名")
    @NotBlank(message = "入住人姓名不能为空")
    private String name;

    @Schema(description = "手机号", requiredMode = Schema.RequiredMode.REQUIRED, example = "13800138000")
    @NotBlank(message = "手机号不能为空")
    private String phone;

    public void setPhone(String phone) {
        this.phone = phone == null ? null : phone.trim();
    }

    @Schema(description = "身份证号")
    private String idNumber;



}