package com.nexloko.lkl.module.hotel.controller.app.lock.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Schema(description = "企业端 - 最近一次门锁安装调试记录回显")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LockInstallLatestRespVO {

    @Schema(description = "是否存在历史记录", example = "true")
    private Boolean hasRecord;

    @Schema(description = "提交时间", example = "2024-01-01 10:00:00")
    private String createTime;

    @Schema(description = "操作人昵称")
    private String operatorNickname;

    @Schema(description = "测试项列表")
    private List<TestItem> testItems;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TestItem {
        @Schema(description = "页签类型", example = "physical")
        private String tabType;

        @Schema(description = "测试项名称")
        private String testItem;

        @Schema(description = "测试结果", example = "正常")
        private String testResult;

        @Schema(description = "测试时间")
        private String testTime;
    }
}
