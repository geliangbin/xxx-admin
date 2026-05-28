package com.nexloko.lkl.module.hotel.controller.admin.roomclean.vo;

import lombok.*;
import java.util.*;
import io.swagger.v3.oas.annotations.media.Schema;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 酒店房间打扫记录分页 Request VO")
@Data
public class RoomCleanPageReqVO extends PageParam {

    @Schema(description = "门店ID", example = "16843")
    private Long storeId;

    @Schema(description = "房间ID", example = "3686")
    private Long roomId;

    @Schema(description = "打扫状态 0:未知 1:未打扫 2:已打扫", example = "1")
    private Integer status;

    @Schema(description = "删除标志（0代表存在 2代表删除）")
    private String delFlag;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "备注", example = "你猜")
    private String remark;

}