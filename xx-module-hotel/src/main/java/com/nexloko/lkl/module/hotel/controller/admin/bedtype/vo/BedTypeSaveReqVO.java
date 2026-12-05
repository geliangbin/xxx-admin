package com.nexloko.lkl.module.hotel.controller.admin.bedtype.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import javax.validation.constraints.*;
import java.math.BigDecimal;

@Schema(description = "管理后台 - 床位类型新增/修改 Request VO")
@Data
public class BedTypeSaveReqVO {

    @Schema(description = "id", requiredMode = Schema.RequiredMode.REQUIRED, example = "20452")
    private Long id;

    @Schema(description = "床位名称（如：单人床、双人床)", example = "王五")
    private String name;

    @Schema(description = "床位宽度")
    private BigDecimal width;

    @Schema(description = "描述", example = "随便")
    private String description;

    @Schema(description = "删除标志（0代表存在 2代表删除）")
    private String delFlag;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "备注", example = "随便")
    private String remark;

}