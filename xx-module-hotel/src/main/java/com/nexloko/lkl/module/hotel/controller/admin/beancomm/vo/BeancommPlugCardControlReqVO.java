package com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 翼数插卡取电控制请求 VO")
@Data
public class BeancommPlugCardControlReqVO {

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "36")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "入住单ID，用于安全校验；订单详情页调用建议必传", example = "1001")
    private Long orderId;

    @Schema(description = "房间ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "2001")
    @NotNull(message = "房间ID不能为空")
    private Long roomId;

    @Schema(description = "是否通电：true=通电，false=断电", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
    @NotNull(message = "是否通电不能为空")
    private Boolean on;

    @Schema(description = "第几个取电开关，默认1", example = "1")
    private Integer positionNo;
}
