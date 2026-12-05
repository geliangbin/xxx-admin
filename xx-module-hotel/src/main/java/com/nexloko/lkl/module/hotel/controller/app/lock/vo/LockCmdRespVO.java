package com.nexloko.lkl.module.hotel.controller.app.lock.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Schema(description = "企业端 - 门锁指令响应")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LockCmdRespVO {

    @Parameter(name = "command", description = "指令码", example = "A0")
    private String command;

    @Parameter(name = "data", description = "指令内容", example = "000000000000000000000000")
    private String data;

    @Parameter(name = "password", description = "离线密码(6位)", example = "123456")
    private String password;

    @Parameter(name = "qrcode", description = "二维码内容")
    private String qrcode;

    @Parameter(name = "qrcodeBase64", description = "二维码Base64图片")
    private String qrcodeBase64;

    @Parameter(name = "cmd1", description = "写卡器指令第一部分(32位)", example = "00000000000000000000000000000000")
    private String cmd1;

    @Parameter(name = "cmd2", description = "写卡器指令第二部分", example = "000000000000000000000000000000")
    private String cmd2;
}