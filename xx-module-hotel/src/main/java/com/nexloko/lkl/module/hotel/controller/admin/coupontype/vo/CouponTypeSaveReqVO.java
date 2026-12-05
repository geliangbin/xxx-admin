package com.nexloko.lkl.module.hotel.controller.admin.coupontype.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import javax.validation.constraints.*;

@Schema(description = "管理后台 - 门店级权益券类型新增/修改 Request VO")
@Data
public class CouponTypeSaveReqVO {

    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "23715")
    private Long id;

    @Schema(description = "所属门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "14299")
    @NotNull(message = "所属门店ID不能为空")
    private Long storeId;

    @Schema(description = "类型编码（门店内唯一）", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "类型编码（门店内唯一）不能为空")
    private String code;

    @Schema(description = "类型名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "张三")
    @NotEmpty(message = "类型名称不能为空")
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

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "备注", example = "你说的对")
    private String remark;

    @Schema(description = "核销开始时间（格式：HH:mm）", example = "06:30")
    private String verifyStartTime;

    @Schema(description = "核销结束时间（格式：HH:mm）", example = "10:30")
    private String verifyEndTime;

}