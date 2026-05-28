package com.nexloko.lkl.module.hotel.controller.admin.testrecord.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import javax.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

@Schema(description = "管理后台 - 门锁测试记录新增/修改 Request VO")
@Data
public class TestRecordSaveReqVO {

    @Schema(description = "序号", requiredMode = Schema.RequiredMode.REQUIRED, example = "8834")
    private Long id;

    @Schema(description = "门锁序列号/唯一编号", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "门锁序列号/唯一编号不能为空")
    private String lockSn;

    @Schema(description = "门锁型号")
    private String lockModel;

    @Schema(description = "测试类型", example = "2")
    private String lockType;

    @Schema(description = "测试结果：1=通过，0=不通过", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "测试结果：1=通过，0=不通过不能为空")
    private Integer testResult;

    @Schema(description = "失败原因", example = "不好")
    private String failReason;

    @Schema(description = "测试人ID", example = "11314")
    private Long testerId;

    @Schema(description = "手机号码")
    private String testerPhone;

    @Schema(description = "测试人姓名", example = "王五")
    private String testerName;

    @Schema(description = "测试时间", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "测试时间不能为空")
    private LocalDateTime testTime;

    @Schema(description = "数据上传时间")
    private LocalDateTime uploadTime;

    @Schema(description = "备注", example = "随便")
    private String remark;

    @Schema(description = "最后一次广播数据")
    private String lastBroadcast;

    @Schema(description = "描述", example = "你猜")
    private String description;

}