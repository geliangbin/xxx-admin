package com.nexloko.lkl.module.hotel.controller.admin.bluetoothtestlog.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Schema(description = "管理后台 - 蓝牙测试日志分组 Response VO")
@Data
public class BluetoothTestLogGroupRespVO {

    @Schema(description = "设备MAC", example = "C51EFC2C8902")
    private String deviceMac;

    @Schema(description = "房间号", example = "801")
    private String roomNum;

    @Schema(description = "操作人", example = "张三")
    private String phone;

    @Schema(description = "操作人手机号", example = "13800138000")
    private String operatorPhone;

    @Schema(description = "创建时间", example = "2024-01-01 10:00:01")
    private String createTime;

    @Schema(description = "成功数", example = "8")
    private Integer successCount;

    @Schema(description = "总数", example = "10")
    private Integer totalCount;

    @Schema(description = "测试项列表")
    private List<TestItemDetail> items;

    @Data
    public static class TestItemDetail {
        @Schema(description = "测试项", example = "假锁预警")
        private String testItem;

        @Schema(description = "测试结果", example = "成功")
        private String testResult;

        @Schema(description = "测试时间", example = "2024-01-01 10:00:00")
        private String testTime;
    }
}