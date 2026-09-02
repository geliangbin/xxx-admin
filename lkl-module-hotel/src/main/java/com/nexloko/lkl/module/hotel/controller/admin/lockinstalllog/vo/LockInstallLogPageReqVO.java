package com.nexloko.lkl.module.hotel.controller.admin.lockinstalllog.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 门锁安装日志分页 Request VO")
@Data
@EqualsAndHashCode(callSuper = true)
public class LockInstallLogPageReqVO extends PageParam {

    @Schema(description = "门店ID", example = "1")
    private Long storeId;

    @Schema(description = "房间号", example = "8001")
    private String roomNickNum;  // 新增

    @Schema(description = "设备MAC", example = "C51EFC2C8902")
    private String deviceMac;

    @Schema(description = "页签类型", example = "physical")
    private String tabType;

    @Schema(description = "测试项名称", example = "面板安装牢固无歪斜")
    private String contentStr;

    @Schema(description = "测试结果", example = "成功")
    private String executeResult;

    @Schema(description = "操作人昵称", example = "张三")
    private String phone;

    @Schema(description = "测试时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;
}