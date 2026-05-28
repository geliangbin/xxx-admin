package com.nexloko.lkl.module.hotel.controller.admin.coupontype.vo;

import lombok.*;
import java.util.*;
import io.swagger.v3.oas.annotations.media.Schema;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 门店级权益券类型分页 Request VO")
@Data
public class CouponTypePageReqVO extends PageParam {

    @Schema(description = "所属门店ID", example = "14299")
    private Long storeId;

    @Schema(description = "类型编码（门店内唯一）")
    private String code;

    @Schema(description = "类型名称", example = "张三")
    private String name;

    @Schema(description = "描述", example = "随便")
    private String description;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "1=启用, 0=停用", example = "1")
    private Integer status;

    @Schema(description = "删除标志（0代表存在 2代表删除）")
    private String delFlag;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "备注", example = "你说的对")
    private String remark;

}