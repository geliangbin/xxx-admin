package com.nexloko.lkl.module.hotel.controller.app.lock.vo;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Schema(description = "企业端 - 门锁上报")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LockReplyReqVO {
    @Parameter(name = "roomId", description = "房间ID", example = "1", required = true)
    private Long roomId;

    @Parameter(name = "storeId", description = "门店ID", example = "1")
    private Long storeId;

    @Parameter(name = "storeCode", description = "门店编码", example = "STORE001")
    private String storeCode;

    @Parameter(name = "deviceMac", description = "设备MAC地址", example = "C51EFC2C8902", required = true)
    private String deviceMac;

    @Parameter(name = "phone", description = "用户手机号", example = "13800138000")
    private String phone;

    @Parameter(name = "content", description = "蓝牙回包内容", example = "B1680F9AA30004F4FFFFFFBC04FF150000031501", required = true)
    private String content;

    @Schema(description = "客户端通过统一接口上报实际收发，旧接口仍返回原业务结果")
    private Boolean unifiedLog;
}