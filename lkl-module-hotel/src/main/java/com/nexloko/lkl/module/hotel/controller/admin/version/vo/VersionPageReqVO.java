package com.nexloko.lkl.module.hotel.controller.admin.version.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 产品统一固件版本分页 Request VO")
@Data
public class VersionPageReqVO extends PageParam {

    private Integer fileType;
    private Long categoryId;
    private Long productId;
    private Long modelId;
    private Integer deviceType;
    private String productName;
    private String alias;
    private String protocol;
    private String deviceModel;
    private String version;
    private String releaseType;
    private String fileSize;
    private String url;
    private String original;

    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

    private String remark;
    private Integer status;
}
