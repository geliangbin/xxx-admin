package com.nexloko.lkl.module.hotel.controller.admin.roomtype.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 房型新增/修改 Request VO")
@Data
public class RoomTypeSaveReqVO {

    @Schema(description = "id，新增为空，修改必传", example = "25240")
    private Long id;

    @Schema(description = "所属门店", requiredMode = Schema.RequiredMode.REQUIRED, example = "14298")
    @NotNull(message = "所属门店不能为空")
    private Long storeId;

    @Schema(description = "名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "豪华大床房")
    @NotBlank(message = "房型名称不能为空")
    private String name;

    @Schema(description = "房间类型字典值", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "房间类型不能为空")
    private String roomType;

    @Schema(description = "房型编号由后端生成；旧客户端即使传入也不会被采用")
    private String code;

    @Schema(description = "床位数", example = "2")
    private Integer bedCount;

    @Schema(description = "面积")
    private Integer area;

    @Schema(description = "最大入住人数")
    private String maxPeople;

    @Schema(description = "描述")
    private String description;
    

    @Schema(description = "备注")
    private String remark;

}