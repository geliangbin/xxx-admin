package com.nexloko.lkl.module.hotel.controller.app.lock.vo;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Schema(description = "企业端 - 门锁广播电量上报")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LockBroadcastReqVO {

    @Parameter(name = "roomId", description = "房间ID", example = "1")
    private Long roomId;

    @Parameter(name = "storeId", description = "门店ID", example = "1")
    private Long storeId;

    @Parameter(name = "storeCode", description = "门店编码", example = "STORE001")
    private String storeCode;

    @Parameter(name = "deviceMac", description = "门锁MAC地址", example = "020000000001", required = true)
    private String deviceMac;

    @Parameter(name = "power", description = "广播解析出的电量百分比", example = "86")
    private Integer power;

    @Parameter(name = "powerHex", description = "广播中的电量HEX字节", example = "56")
    private String powerHex;

    @Parameter(name = "rawData", description = "完整广播HEX数据")
    private String rawData;

    @Parameter(name = "activation", description = "激活状态字段", example = "0001")
    private String activation;

    @Parameter(name = "protocolVersion", description = "协议版本", example = "20")
    private String protocolVersion;

    @Parameter(name = "hardwareVersion", description = "硬件版本", example = "01")
    private String hardwareVersion;

    @Parameter(name = "firmwareVersion", description = "固件版本", example = "70")
    private String firmwareVersion;

    @Parameter(name = "lockStatus", description = "锁体状态", example = "E0")
    private String lockStatus;

    @Schema(description = "原始广播已由统一日志接口采集，仅保留旧接口的电量更新；旧客户端不传")
    private Boolean unifiedLog;
}
