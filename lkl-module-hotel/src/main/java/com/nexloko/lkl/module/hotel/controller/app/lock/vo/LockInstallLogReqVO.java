package com.nexloko.lkl.module.hotel.controller.app.lock.vo;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Schema(description = "企业端 - 门锁安装日志上报")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LockInstallLogReqVO {
    @Parameter(name = "storeCode", description = "门店编码", example = "STORE001", required = true)
    private String storeCode;

    @Parameter(name = "storeId", description = "门店ID", example = "1", required = true)
    private Long storeId;

    @Parameter(name = "deviceMac", description = "门锁MAC地址", example = "C51EFC2C8902", required = true)
    private String deviceMac;

    @Parameter(name = "roomNickNum", description = "房间号", example = "8001")
    private String roomNickNum;

    @Parameter(name = "testItems", description = "测试项列表", required = true)
    private List<TestItem> testItems;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TestItem {
        @Parameter(name = "tabType", description = "类型", example = "physical", required = true)
        private String tabType;
        
        @Parameter(name = "testItem", description = "测试项名称", example = "面板安装牢固无歪斜", required = true)
        private String testItem;

        @Parameter(name = "testResult", description = "测试结果", example = "成功", required = true)
        private String testResult;

        @Parameter(name = "testTime", description = "测试时间", example = "2024-01-01 10:00:00", required = true)
        private String testTime;
    }
}