package com.nexloko.lkl.module.hotel.controller.admin.build.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import javax.validation.constraints.*;

@Schema(description = "管理后台 - 楼栋新增/修改 Request VO")
@Data
public class BuildSaveReqVO {

    @Schema(description = "id", requiredMode = Schema.RequiredMode.REQUIRED, example = "8064")
    private Long id;

    @Schema(description = "所属门店", example = "29263")
    private Long storeId;

    @Schema(description = "名称", example = "张三")
    private String name;

    @Schema(description = "系统唯一编码，由后端自动生成；前端传入值会被忽略", accessMode = Schema.AccessMode.READ_ONLY)
    private String code;

    @Schema(description = "楼栋关系映射（对应门锁的，只能1-8栋）")
    private String bitNumber;

    @Schema(description = "描述", example = "你猜")
    private String description;

    @Schema(description = "删除标志（0代表存在 2代表删除）")
    private String delFlag;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "备注", example = "你猜")
    private String remark;

}