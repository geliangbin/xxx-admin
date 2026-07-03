package com.nexloko.lkl.module.hotel.controller.admin.version.vo;

import lombok.*;
import java.util.*;
import io.swagger.v3.oas.annotations.media.Schema;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 版本升级分页 Request VO")
@Data
public class VersionPageReqVO extends PageParam {

    @Schema(description = "文件类型（1=智能门锁固件包，2=发卡器驱动包，3=固件升级包）", example = "1")
    private Integer fileType;

    @Schema(description = "别名")
    private String alias;

    @Schema(description = "协议版本")
    private String protocol;

    @Schema(description = "硬件型号")
    private String deviceModel;

    @Schema(description = "固件版本")
    private String version;

    @Schema(description = "文件大小")
    private String fileSize;

    @Schema(description = "url地址", example = "https://www.iocoder.cn")
    private String url;

    @Schema(description = "文件名")
    private String original;

    @Schema(description = "创建时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

    @Schema(description = "备注", example = "你说的对")
    private String remark;

    @Schema(description = "状态（1=开启，0=关闭）", example = "2")
    private Integer status;

}