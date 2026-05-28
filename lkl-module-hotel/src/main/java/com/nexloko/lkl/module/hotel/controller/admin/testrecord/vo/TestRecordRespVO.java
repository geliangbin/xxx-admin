package com.nexloko.lkl.module.hotel.controller.admin.testrecord.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 门锁测试记录 Response VO")
@Data
@ExcelIgnoreUnannotated
public class TestRecordRespVO {

    @Schema(description = "序号", requiredMode = Schema.RequiredMode.REQUIRED, example = "8834")
    @ExcelProperty("序号")
    private Long id;

    @Schema(description = "门锁序列号/唯一编号", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("门锁序列号/唯一编号")
    private String lockSn;

    @Schema(description = "门锁型号")
    @ExcelProperty("门锁型号")
    private String lockModel;

    @Schema(description = "测试类型", example = "2")
    @ExcelProperty("测试类型")
    private String lockType;

    @Schema(description = "测试结果：1=通过，0=不通过", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("测试结果：1=通过，0=不通过")
    private Integer testResult;

    @Schema(description = "失败原因", example = "不好")
    @ExcelProperty("失败原因")
    private String failReason;

    @Schema(description = "测试人ID", example = "11314")
    @ExcelProperty("测试人ID")
    private Long testerId;

    @Schema(description = "手机号码")
    @ExcelProperty("手机号码")
    private String testerPhone;

    @Schema(description = "测试人姓名", example = "王五")
    @ExcelProperty("测试人姓名")
    private String testerName;

    @Schema(description = "测试时间", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("测试时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime testTime;

    @Schema(description = "数据上传时间")
    @ExcelProperty("数据上传时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime uploadTime;

    @Schema(description = "备注", example = "随便")
    @ExcelProperty("备注")
    private String remark;

    @Schema(description = "创建时间")
    @ExcelProperty("创建时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @Schema(description = "最后一次广播数据")
    @ExcelProperty("最后一次广播数据")
    private String lastBroadcast;

    @Schema(description = "描述", example = "你猜")
    @ExcelProperty("描述")
    private String description;
}