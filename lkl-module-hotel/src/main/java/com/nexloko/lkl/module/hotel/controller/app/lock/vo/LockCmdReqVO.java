package com.nexloko.lkl.module.hotel.controller.app.lock.vo;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Schema(description = "企业端 - 门锁")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public  class LockCmdReqVO {
    @Parameter(name = "code", description = "指令码：A0对时/A2激活/A4开锁", example = "A4", required = true)
    private String code;

    @Parameter(name = "macValue", description = "设备MAC地址", example = "C51EFC2C8902", required = true)
    private String macValue;

    @Parameter(name = "storeId", description = "门店ID", example = "1", required = true)
    private Long storeId;

    @Parameter(name = "storeCode", description = "门店编码", example = "STORE001", required = true)
    private String storeCode;

    @Parameter(name = "phone", description = "用户手机号", example = "13800138000")
    private String phone;

    @Parameter(name = "content", description = "指令内容(A2激活时使用)", example = "STORE001")
    private String content;

    @Parameter(name = "function_mode", description = "功能模式(A2激活时使用)", example = "09")
    private String functionMode;

    @Parameter(name = "needPassword", description = "是否需要生成离线密码", example = "true")
    private Boolean needPassword;

    @Parameter(name = "needQrcode", description = "是否需要生成二维码", example = "false")
    private Boolean needQrcode;

    @Parameter(name = "building", description = "楼栋标识(A4开锁时使用)", example = "00")
    private String building;

    @Parameter(name = "floor", description = "楼层标识(A4开锁时使用)", example = "0000")
    private String floor;

    @Parameter(name = "baseId", description = "基准ID(A4开锁时使用)", example = "00000000")
    private String baseId;

    @Parameter(name = "validSeconds", description = "指令有效期秒数(A4开锁时使用)", example = "10")
    private Integer validSeconds;
}