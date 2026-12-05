package com.nexloko.lkl.module.system.controller.admin.helpdoc.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 帮助中心文档新增/修改 Request VO")
@Data
public class HelpDocSaveReqVO {

    @Schema(description = "编号")
    private Long id;

    @Schema(description = "标题", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "文档标题不能为空")
    private String title;

    @Schema(description = "文档链接", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "文档链接不能为空")
    private String url;

    @Schema(description = "显示排序", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "显示排序不能为空")
    private Integer sort;

    @Schema(description = "状态：0=启用，1=停用", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "状态不能为空")
    private Integer status;

    @Schema(description = "备注")
    private String remark;
}
