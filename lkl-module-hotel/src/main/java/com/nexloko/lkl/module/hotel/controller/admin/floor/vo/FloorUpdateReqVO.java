package com.nexloko.lkl.module.hotel.controller.admin.floor.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 酒店楼层修改 Request VO")
@Data
@EqualsAndHashCode(callSuper = true)
public class FloorUpdateReqVO extends FloorBaseVO {

    @Schema(description = "主键 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "楼层 ID 不能为空")
    private Long id;
}