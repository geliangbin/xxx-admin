package com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.nexloko.lkl.framework.common.util.date.LocalDateTimeUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Schema(description = "管理后台 - 入住单入住人 Response VO")
public class LiveOrderGuestRespVO {

    @Schema(description = "入住人ID")
    private Long id;

    @Schema(description = "入住单ID")
    private Long orderId;

    @Schema(description = "入住单编号")
    private String orderCode;

    @Schema(description = "入住单状态")
    private Integer orderStatus;

    @Schema(description = "房间ID")
    private Long roomId;

    @Schema(description = "房间号")
    private String roomNickNum;

    @Schema(description = "姓名")
    private String name;

    @Schema(description = "手机号")
    private String phone;

    @Schema(description = "证件号")
    private String idNumber;

    @Schema(description = "入住时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime liveInAt;

    @Schema(description = "退房时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime liveOutAt;

    @Schema(description = "入住人状态")
    private Integer status;

    @Schema(description = "是否主入住人")
    private Integer isMain;

    @Schema(description = "备注")
    private String remark;
}