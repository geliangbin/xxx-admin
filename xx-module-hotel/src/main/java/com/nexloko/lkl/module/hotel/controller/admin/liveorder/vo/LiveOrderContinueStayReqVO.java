package com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.nexloko.lkl.framework.common.util.date.LocalDateTimeUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.time.LocalDateTime;

/**
 * 入住单续住请求 VO
 */
@Data
public class LiveOrderContinueStayReqVO {

    /**
     * 订单ID
     */
    @NotNull(message = "订单ID不能为空")
    private Long orderId;

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "36")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;
    /**
     * 房间ID
     */
    @NotNull(message = "房间ID不能为空")
    private Long roomId;

    /**
     * 新退房时间
     */
    @NotNull(message = "新退房时间不能为空")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime extendStayTime;

    /**
     * 备注
     */
    @Size(max = 500, message = "备注长度不能超过500")
    private String remark;

    /**
     * APP 申请续房工单ID（h_room_extension.id）
     */
    private Long workOrderId;

    /**
     * 聊天记录ID（h_chat_record.id）
     */
    private Long chatId;
}