package com.nexloko.lkl.module.hotel.controller.admin.roomtypebed.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 房间类型-床位类型关联列表 Request VO")
@Data
public class RoomTypeBedListReqVO {

    @Schema(description = "房间类型ID", example = "1")
    private Long roomTypeId;

    @Schema(description = "床位类型ID", example = "2")
    private Long bedTypeId;

    @Schema(description = "床位数量", example = "2")
    private Integer quantity;

    @Schema(description = "删除标志", example = "0")
    private Integer delFlag;

    @Schema(description = "创建者", example = "admin")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime[] createTime;

    @Schema(description = "更新者", example = "admin")
    private String updateBy;

    @Schema(description = "备注", example = "标准双床房")
    private String remark;
}