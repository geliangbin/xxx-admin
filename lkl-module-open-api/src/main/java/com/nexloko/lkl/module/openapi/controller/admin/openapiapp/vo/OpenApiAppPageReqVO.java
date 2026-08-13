package com.nexloko.lkl.module.openapi.controller.admin.openapiapp.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 第三方应用分页 Request VO")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class OpenApiAppPageReqVO extends PageParam {

    @Schema(description = "门店ID", example = "1")
    private Long storeId;

    @Schema(description = "应用名称", example = "测试应用")
    private String appName;

    @Schema(description = "应用ID", example = "test_app_001")
    private String appId;

    @Schema(description = "状态（0-禁用 1-启用）", example = "1")
    private Integer status;

    @Schema(description = "接口权限范围", example = "basic")
    private String apiScope;

    @Schema(description = "创建时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}