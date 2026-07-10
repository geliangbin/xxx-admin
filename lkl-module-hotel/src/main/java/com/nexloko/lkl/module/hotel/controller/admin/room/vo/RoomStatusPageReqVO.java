package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理后台 - 房态分页 Request VO")
@Data
public class RoomStatusPageReqVO extends PageParam {

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "47")
    private Long storeId;

    @Schema(description = "房号关键字，模糊匹配展示房号 nickNum / 内部房号 num", example = "805")
    private String keyword;

    @Schema(description = "楼栋ID", example = "1")
    private Long buildId;

    @Schema(description = "楼层ID", example = "1")
    private Long floorId;

    @Schema(description = "房型ID", example = "1")
    private Long typeId;

    @Schema(description = "入住筛选：1=入住中，0=空房/非入住中", example = "1")
    private Integer liveStatus;

    @Schema(description = "启用状态：1=启用，0=停用", example = "1")
    private String status;

    @Schema(description = "清洁状态：干净房 / 脏房", example = "脏房")
    private String cleanState;
}
