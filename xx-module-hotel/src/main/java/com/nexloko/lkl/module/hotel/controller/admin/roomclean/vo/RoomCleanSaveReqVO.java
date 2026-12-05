package com.nexloko.lkl.module.hotel.controller.admin.roomclean.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import javax.validation.constraints.*;

@Schema(description = "管理后台 - 酒店房间打扫记录新增/修改 Request VO")
@Data
public class RoomCleanSaveReqVO {

    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "28083")
    private Long id;

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "16843")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "房间ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "3686")
    @NotNull(message = "房间ID不能为空")
    private Long roomId;

    @Schema(description = "打扫状态 0:未知 1:未打扫 2:已打扫", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "打扫状态 0:未知 1:未打扫 2:已打扫不能为空")
    private Integer status;

    @Schema(description = "删除标志（0代表存在 2代表删除）")
    private String delFlag;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "备注", example = "你猜")
    private String remark;

}