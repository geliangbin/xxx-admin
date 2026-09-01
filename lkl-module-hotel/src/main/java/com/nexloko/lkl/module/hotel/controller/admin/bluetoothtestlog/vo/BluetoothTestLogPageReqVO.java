package com.nexloko.lkl.module.hotel.controller.admin.bluetoothtestlog.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 蓝牙测试日志分页 Request VO")
@Data
@EqualsAndHashCode(callSuper = true)
public class BluetoothTestLogPageReqVO extends PageParam {

    @Schema(description = "门店ID", example = "1")
    private Long storeId;

    @Schema(description = "设备MAC", example = "C51EFC2C8902")
    private String deviceMac;

    @Schema(description = "房号", example = "8888")
    private String roomNum;

    @Schema(description = "测试项关键字（模糊匹配JSON中的测试项名称）", example = "对时")
    private String contentStr;

    @Schema(description = "测试结果关键字（模糊匹配JSON中的测试结果）", example = "成功")
    private String executeResult;

    @Schema(description = "操作人昵称", example = "张三")
    private String phone;

    @Schema(description = "创建时间范围")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;
}