package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import javax.validation.constraints.NotNull;

/**
 * 修改酒店写卡器 ReqVO
 */
@Schema(description = "管理后台 - 修改酒店写卡器 Request VO")
@Data
@EqualsAndHashCode(callSuper = true)
public class WriteCardUpdateReqVO extends WriteCardBaseVO {

    @Schema(description = "编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "编号不能为空")
    private Long id;

}