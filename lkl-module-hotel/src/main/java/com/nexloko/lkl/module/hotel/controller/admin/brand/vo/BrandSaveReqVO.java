package com.nexloko.lkl.module.hotel.controller.admin.brand.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 品牌新增/修改 Request VO")
@Data
public class BrandSaveReqVO {

    @Schema(description = "id", requiredMode = Schema.RequiredMode.REQUIRED, example = "3854")
    private Integer id;

    @Schema(description = "不再使用，所属集团ID", example = "19422")
    private Long groupId;

    @Schema(description = "所属门店ID", example = "1001")
    private Long storeId;

    @Schema(description = "不再使用，所属集团", example = "赵六")
    private String groupName;

    @Schema(description = "名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "赵六")
    @NotEmpty(message = "名称不能为空")
    private String name;

    @Schema(description = "不再使用，编码")
    private String code;

    @Schema(description = "不再使用，所属区域")
    private String region;

    @Schema(description = "不再使用，logo")
    private String logo;

    @Schema(description = "描述", example = "你说的对")
    private String description;

    @Schema(description = "状态（0=正常，1=停用）", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "状态（0=正常，1=停用）不能为空")
    private Integer status;


    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "备注", example = "随便")
    private String remark;

    @Schema(description = "不再使用，管理员用户ID", example = "30847")
    private Integer managerId;

}