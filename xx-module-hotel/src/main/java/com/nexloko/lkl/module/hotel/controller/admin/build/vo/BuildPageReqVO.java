package com.nexloko.lkl.module.hotel.controller.admin.build.vo;

import lombok.*;
import java.util.*;
import io.swagger.v3.oas.annotations.media.Schema;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 楼栋分页 Request VO")
@Data
public class BuildPageReqVO extends PageParam {

    @Schema(description = "所属门店", example = "29263")
    private Long storeId;

    @Schema(description = "名称", example = "张三")
    private String name;

    @Schema(description = "楼栋编码")
    private String code;

    @Schema(description = "楼栋关系映射（对应门锁的，只能1-8栋）")
    private String bitNumber;

    @Schema(description = "描述", example = "你猜")
    private String description;

    @Schema(description = "删除标志（0代表存在 2代表删除）")
    private String delFlag;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "备注", example = "你猜")
    private String remark;

}