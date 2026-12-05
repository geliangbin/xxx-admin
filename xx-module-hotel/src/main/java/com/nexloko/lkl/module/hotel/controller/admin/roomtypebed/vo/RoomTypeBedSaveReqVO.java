package com.nexloko.lkl.module.hotel.controller.admin.roomtypebed.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import javax.validation.constraints.*;

@Schema(description = "管理后台 - 房间类型-床位类型关联新增/修改 Request VO")
@Data
public class RoomTypeBedSaveReqVO {

    @Schema(description = "id", requiredMode = Schema.RequiredMode.REQUIRED, example = "13381")
    private Long id;

    @Schema(description = "房间类型关联id", example = "4720")
    private Long roomTypeId;

    @Schema(description = "床位类型id", example = "31210")
    private Long bedTypeId;

    @Schema(description = "床位数")
    private Integer quantity;

    @Schema(description = "删除标志（0代表存在 2代表删除）")
    private String delFlag;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "备注", example = "你猜")
    private String remark;

}