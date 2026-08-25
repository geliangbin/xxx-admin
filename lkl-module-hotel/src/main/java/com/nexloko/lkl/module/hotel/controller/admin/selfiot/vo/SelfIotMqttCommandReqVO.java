package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/** 管理后台按 cmdType + cmdSubType + content 动态下发 MQTT 指令。 */
@Data
public class SelfIotMqttCommandReqVO {

    @NotNull(message = "bindId不能为空")
    private Long bindId;

    /** 4字节无符号指令ID；为空时使用后台当前UTC秒。 */
    @Min(value = 0, message = "commandId不能小于0")
    @Max(value = 4294967295L, message = "commandId不能大于0xFFFFFFFF")
    private Long commandId;

    /** 1字节HEX，例如 F0。 */
    @NotBlank(message = "cmdType不能为空")
    private String cmdType;

    /** 1字节HEX，例如 04。 */
    @NotBlank(message = "cmdSubType不能为空")
    private String cmdSubType;

    /** content 的 HEX 表达；与 contentText 只能填写一个。 */
    private String contentHex;

    /** content 文本，后台严格按 UTF-8 转换；与 contentHex 只能填写一个。 */
    private String contentText;

    /** 完整下行帧尾部3字节校验密码；与checksumHex必须同时填写。 */
    private String checkPasswordHex;

    /** 完整下行帧尾部1字节校验位；与checkPasswordHex必须同时填写。 */
    private String checksumHex;

    @Min(value = 1, message = "expireSeconds不能小于1")
    @Max(value = 3600, message = "expireSeconds不能大于3600")
    private Integer expireSeconds = 60;
}
