package com.nexloko.lkl.module.hotel.controller.app.card.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Schema(description = "企业端 - NFC制卡指令响应")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class NfcCardRespVO {

    @Parameter(name = "command", description = "指令头(A4/A2/A0等)", example = "A4")
    private String command;

    @Parameter(name = "data", description = "完整指令内容", example = "A42944216A72D1600000006A51ACF10A025DB004")
    private String data;

    @Parameter(name = "extend", description = "扩展数据(扇区、密钥、卡号等)")
    private Map<String, Object> extend;
}