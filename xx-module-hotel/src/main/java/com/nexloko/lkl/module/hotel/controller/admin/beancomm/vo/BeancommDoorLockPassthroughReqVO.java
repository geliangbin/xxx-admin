package com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 门锁透传开门 Request VO")
@Data
public class BeancommDoorLockPassthroughReqVO {

    @Schema(description = "我方门店ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "我方房间ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "房间ID不能为空")
    private Long roomId;

    @Schema(description = "入住单ID，可选，用于日志/业务关联")
    private Long orderId;

    @Schema(description = "h_room_device_bind.id。必须传入需要透传的翼数设备绑定ID，避免同房多设备误控", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "设备绑定ID不能为空")
    private Long bindId;

    @Schema(description = "开门动作：normal=普通开门(0x0D)，emergency=应急开门(0x0E)；旧 open 兼容为 normal", requiredMode = Schema.RequiredMode.REQUIRED, example = "normal")
    @NotBlank(message = "开门动作不能为空")
    private String command;

    @Schema(description = "可选：本次直接下发的透传 HEX。为空时后端每次动态生成 10B A4 开门指令")
    private String data;

    @Schema(description = "兼容旧字段：真实门锁 MAC。10B A4 开门指令不再依赖该字段")
    private String lockMac;

    @Schema(description = "兼容旧字段：A4 楼栋标识。10B A4 开门指令不再依赖该字段")
    private String buildNum;

    @Schema(description = "兼容旧字段：A4 楼层标识。10B A4 开门指令不再依赖该字段")
    private String floorNum;

    @Schema(description = "兼容旧字段：A4 基准ID。10B A4 开门指令不再依赖该字段")
    private String baseId;

    @Schema(description = "可选：A4 功能模式。为空时 normal 默认 0D，emergency 默认 0E")
    private String functionMode;

    @Schema(description = "可选：A4 有效秒数，默认 10 秒")
    private Integer validSeconds;

    @Schema(description = "平台来源：C_CLIENT_RCU=C端RCU下发，ADMIN_RCU=后台RCU下发；管理后台不传时默认 ADMIN_RCU")
    private String platformSource;

    @Schema(description = "上传用户/手机号：C端RCU下发时传住客手机号；后台不传时自动取当前登录用户名")
    private String uploadUser;
}
