package com.nexloko.lkl.module.hotel.controller.admin.brand.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 品牌 Response VO")
@Data
@ExcelIgnoreUnannotated
public class BrandRespVO {

    @Schema(description = "id", requiredMode = Schema.RequiredMode.REQUIRED, example = "3854")
    @ExcelProperty("id")
    private Integer id;

    @Schema(description = "不再使用，所属集团ID", example = "19422")
    @ExcelProperty("不再使用，所属集团ID")
    private Long groupId;

    @Schema(description = "所属门店ID", example = "1001")
    @ExcelProperty("所属门店ID")
    private Long storeId;

    @Schema(description = "不再使用，所属集团", example = "赵六")
    @ExcelProperty("不再使用，所属集团")
    private String groupName;

    @Schema(description = "名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "赵六")
    @ExcelProperty("名称")
    private String name;

    @Schema(description = "不再使用，编码")
    @ExcelProperty("不再使用，编码")
    private String code;

    @Schema(description = "不再使用，所属区域")
    @ExcelProperty("不再使用，所属区域")
    private String region;

    @Schema(description = "不再使用，logo")
    @ExcelProperty("不再使用，logo")
    private String logo;

    @Schema(description = "描述", example = "你说的对")
    @ExcelProperty("描述")
    private String description;

    @Schema(description = "状态（0=正常，1=停用）", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty("状态（0=正常，1=停用）")
    private Integer status;

    @Schema(description = "删除标志（0代表存在，2代表删除）", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("删除标志（0代表存在，2代表删除）")
    private Integer delFlag;

    @Schema(description = "创建者")
    @ExcelProperty("创建者")
    private String createBy;

    @Schema(description = "创时间")
    @ExcelProperty("创时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者")
    @ExcelProperty("更新者")
    private String updateBy;

    @Schema(description = "备注", example = "随便")
    @ExcelProperty("备注")
    private String remark;

    @Schema(description = "不再使用，管理员用户ID", example = "30847")
    @ExcelProperty("不再使用，管理员用户ID")
    private Integer managerId;

}
