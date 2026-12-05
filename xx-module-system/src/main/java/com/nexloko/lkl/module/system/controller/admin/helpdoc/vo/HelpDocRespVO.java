package com.nexloko.lkl.module.system.controller.admin.helpdoc.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 帮助中心文档 Response VO")
@Data
@ExcelIgnoreUnannotated
public class HelpDocRespVO {

    @Schema(description = "编号")
    @ExcelProperty("编号")
    private Long id;

    @Schema(description = "标题")
    @ExcelProperty("标题")
    private String title;

    @Schema(description = "文档链接")
    @ExcelProperty("文档链接")
    private String url;

    @Schema(description = "显示排序")
    @ExcelProperty("显示排序")
    private Integer sort;

    @Schema(description = "状态：0=启用，1=停用")
    @ExcelProperty("状态")
    private Integer status;

    @Schema(description = "备注")
    @ExcelProperty("备注")
    private String remark;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
