package com.nexloko.lkl.module.hotel.controller.admin.bluetoothtestlog.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理后台 - 蓝牙测试日志 Response VO")
@Data
public class BluetoothTestLogRespVO {

    @Schema(description = "ID", example = "1")
    private String id;

    @Schema(description = "门店ID", example = "1")
    private Long storeId;

    @Schema(description = "门店编码", example = "STORE001")
    private String storeCode;

    @Schema(description = "门店名称", example = "测试酒店")
    private String storeName;

    @Schema(description = "设备MAC", example = "C51EFC2C8902")
    private String deviceMac;

    @Schema(description = "测试项", example = "假锁预警")
    private String contentStr;

    @Schema(description = "测试结果", example = "成功")
    private String executeResult;

    @Schema(description = "操作人", example = "张三")
    private String phone;

    @Schema(description = "操作人手机号", example = "13800138000")
    private String operatorPhone;

    @Schema(description = "测试时间", example = "2024-01-01 10:00:00")
    private String sendTime;

    @Schema(description = "后台接收时间", example = "2024-01-01 10:00:01")
    private String createTime;
}