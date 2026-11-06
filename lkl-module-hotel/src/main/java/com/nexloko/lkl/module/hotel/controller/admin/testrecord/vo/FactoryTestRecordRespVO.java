package com.nexloko.lkl.module.hotel.controller.admin.testrecord.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;
import cn.idev.excel.annotation.*;

@Schema(description = "管理后台 - 工厂测试记录 Response VO")
@Data
@ExcelIgnoreUnannotated
public class FactoryTestRecordRespVO {

    @Schema(description = "序号", requiredMode = Schema.RequiredMode.REQUIRED, example = "20721")
    @ExcelProperty("序号")
    private Long id;

    @Schema(description = "类型（1=组装测试，2=现场安装）", example = "1")
    @ExcelProperty("类型（1=组装测试，2=现场安装）")
    private Integer type;

    @Schema(description = "门锁序列号/唯一编号")
    @ExcelProperty("门锁序列号/唯一编号")
    private String lockSn;

    @Schema(description = "测试结果：1=通过，0=不通过")
    @ExcelProperty("测试结果：1=通过，0=不通过")
    private String testResult;

    @Schema(description = "测试人ID", example = "17323")
    @ExcelProperty("测试人ID")
    private Long testerId;

    @Schema(description = "手机号码")
    @ExcelProperty("手机号码")
    private String testerPhone;

    @Schema(description = "测试人姓名", example = "李四")
    @ExcelProperty("测试人姓名")
    private String testerName;

    @Schema(description = "最后一次广播数据")
    @ExcelProperty("最后一次广播数据")
    private String lastBroadcast;

    @Schema(description = "描述", example = "你猜")
    @ExcelProperty("描述")
    private String description;

    @Schema(description = "创建时间")
    @ExcelProperty("创建时间")
    private LocalDateTime createTime;

}