package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.nexloko.lkl.framework.common.util.date.LocalDateTimeUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * 管理后台 - 普通房卡制卡 Request VO
 */
@Data
@Schema(description = "管理后台 - 普通房卡制卡 Request VO")
public class ProductionCardReqVO {

    @Schema(description = "酒店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "酒店ID不能为空")
    private Long storeId;

    @Schema(description = "入住单ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1001")
    @NotNull(message = "入住单ID不能为空")
    private Long orderId;

    @Schema(description = "房间ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "101")
    @NotNull(message = "房间ID不能为空")
    private Long roomId;

    @Schema(description = "卡号", requiredMode = Schema.RequiredMode.REQUIRED, example = "04AABBCCDD")
    @NotBlank(message = "卡号不能为空")
    private String cardNumber;

    @Schema(description = "发卡来源：B端NFC制卡 / C端小程序制卡 / 写卡器发卡", example = "写卡器发卡")
    private String type;

    /**
     * 这里保留旧逻辑：
     *
     * 旧代码是 hCardRecord.getBaseId().contains("否")
     *
     * 所以这里仍然叫 baseId。
     * 前端如果传“否”，表示不强制生成新的 baseId；
     * 否则重新生成新的 baseId。
     */
    @Schema(description = "baseId生成策略，包含“否”表示优先使用已有 baseIdCustomer", example = "否")
    @NotBlank(message = "baseId参数不能为空")
    private String baseId;

    @Schema(description = "卡类型：制作房卡/楼层卡/楼栋卡/通卡", requiredMode = Schema.RequiredMode.REQUIRED, example = "制作房卡")
    @NotBlank(message = "卡类型不能为空")
    private String cardType;

    @Schema(description = "状态：0=已过期，1=生效中，2=已重制，3=已失效，4=制卡失败，5=待写卡确认", example = "1")
    private Integer status;

    @Schema(description = "开门权限：普通卡/应急卡", example = "普通卡")
    private String permission;

    @Schema(description = "楼层数组")
    private String floorArr;

    @Schema(description = "楼栋数组")
    private String buildArr;

    @Schema(description = "有效时间，旧逻辑实际以订单退房时间为准")
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime validTime;
}