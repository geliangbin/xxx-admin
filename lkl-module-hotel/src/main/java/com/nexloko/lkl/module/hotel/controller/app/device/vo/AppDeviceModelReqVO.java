package com.nexloko.lkl.module.hotel.controller.app.device.vo;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Schema(description = "APP端 - 获取设备门锁型号请求")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppDeviceModelReqVO {

    @Parameter(name = "storeId", description = "门店ID", required = true, example = "1")
    private Long storeId;

    @Parameter(name = "deviceMac", description = "设备MAC地址(不带冒号,全部大写)", required = true, example = "C51EFC2C8902")
    private String deviceMac;

    @Parameter(name = "deviceType", description = "设备类型：1门锁，2干接点模块，3门锁模块，4取电开关，5蓝牙485模块，6发卡器，7网关，8梯禁，9门禁", required = true, example = "1")
    private Integer deviceType;
}