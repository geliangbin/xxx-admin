package com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.nexloko.lkl.framework.common.util.date.LocalDateTimeUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

@Schema(description = "管理后台 - 入住单新增/修改 Request VO")
@Data
public class LiveOrderSaveReqVO {

    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "32573")
    private Long id;

    @Schema(description = "订单编号")
    private String code;

    @Schema(description = "门店ID，必须传", requiredMode = Schema.RequiredMode.REQUIRED, example = "36")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "房间ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "15779")
    @NotNull(message = "房间ID不能为空")
    private Long roomId;

    @Schema(description = "入住状态 0:未知 1:入住中 2:已退房", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "入住状态 0:未知 1:入住中 2:已退房不能为空")
    private Integer status;

    @Schema(description = "入住时间", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "入住时间不能为空")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime liveInAt;

    @Schema(description = "退房时间", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "退房时间不能为空")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime liveOutAt;

    @Schema(description = "原订单ID（用于换房关联）", example = "28447")
    private Long originalOrderId;

    @Schema(description = "是否被换房替代：0=否, 1=是")
    private Integer isReplaced;


    @Schema(description = "备注", example = "随便")
    private String remark;

    @Schema(description = "创建者", example = "创建者")
    private String creator;

    @Schema(description = "更新者", example = "更新者")
    private String updater;

}