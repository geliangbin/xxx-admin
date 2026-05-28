package com.nexloko.lkl.module.hotel.controller.admin.testrecord.vo;

import lombok.*;
import java.util.*;
import io.swagger.v3.oas.annotations.media.Schema;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 门锁测试记录分页 Request VO")
@Data
public class TestRecordPageReqVO extends PageParam {

    @Schema(description = "门锁序列号/唯一编号")
    private String lockSn;

    @Schema(description = "门锁型号")
    private String lockModel;

    @Schema(description = "测试类型", example = "2")
    private String lockType;

    @Schema(description = "测试结果：1=通过，0=不通过")
    private Integer testResult;

    @Schema(description = "失败原因", example = "不好")
    private String failReason;

    @Schema(description = "测试人ID", example = "11314")
    private Long testerId;

    @Schema(description = "手机号码")
    private String testerPhone;

    @Schema(description = "测试人姓名", example = "王五")
    private String testerName;


    @Schema(description = "备注", example = "随便")
    private String remark;


    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime[] testTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime[] uploadTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime[] createTime;


    @Schema(description = "最后一次广播数据")
    private String lastBroadcast;

    @Schema(description = "描述", example = "你猜")
    private String description;

}