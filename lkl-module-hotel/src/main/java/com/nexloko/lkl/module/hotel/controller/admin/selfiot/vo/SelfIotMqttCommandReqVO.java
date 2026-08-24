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

    @Min(value = 1, message = "expireSeconds不能小于1")
    @Max(value = 3600, message = "expireSeconds不能大于3600")
    private Integer expireSeconds = 60;
}
