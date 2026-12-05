package com.nexloko.lkl.module.hotel.controller.admin.build.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.Valid;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.util.List;

@Schema(description = "管理后台 - 楼栋批量新增 Request VO")
@Data
public class BuildBatchCreateReqVO {

    @Schema(description = "门店 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    @NotNull(message = "请选择所属门店")
    private Long storeId;

    @Schema(description = "楼栋列表", requiredMode = Schema.RequiredMode.REQUIRED)
    @Valid
    @NotEmpty(message = "请至少填写一条楼栋数据")
    private List<BuildBatchItemReqVO> buildList;

}