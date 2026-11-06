package com.nexloko.lkl.module.hotel.controller.admin.testrecord.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import javax.validation.constraints.*;

@Schema(description = "管理后台 - 工厂测试记录新增/修改 Request VO")
@Data
public class FactoryTestRecordSaveReqVO {

    @Schema(description = "工厂测试id")
    private Long id;

    @Schema(description = "测试结果：1=通过，0=不通过")
    private String testResult;

    @Schema(description = "测试人ID", example = "17323")
    private Long testerId;

    @Schema(description = "手机号码")
    private String testerPhone;

    @Schema(description = "测试人姓名", example = "李四")
    private String testerName;

    @Schema(description = "最后一次广播数据")
    private String lastBroadcast;

    @Schema(description = "描述", example = "你猜")
    private String description;

}