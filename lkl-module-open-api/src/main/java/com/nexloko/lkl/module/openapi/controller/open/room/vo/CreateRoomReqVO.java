package com.nexloko.lkl.module.openapi.controller.open.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Data
@Schema(description = "第三方API - 创建房间 Request VO")
public class CreateRoomReqVO {

    @Schema(description = "门店ID（AOP自动注入）", example = "31")
    private Long storeId;

    @Schema(description = "楼栋ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "楼栋ID不能为空")
    private Long buildId;

    @Schema(description = "楼层ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "楼层ID不能为空")
    private Long floorId;

    @Schema(description = "房间类型ID", example = "1")
    private Long typeId;

    @Schema(description = "房间号", requiredMode = Schema.RequiredMode.REQUIRED, example = "801")
    @NotBlank(message = "房间号不能为空")
    private String roomNo;

    @Schema(description = "房间名称", example = "801房")
    private String roomName;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

}