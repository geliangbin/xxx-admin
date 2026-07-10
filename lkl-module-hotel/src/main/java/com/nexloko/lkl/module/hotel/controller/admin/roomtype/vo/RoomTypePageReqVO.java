package com.nexloko.lkl.module.hotel.controller.admin.roomtype.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 房型分页 Request VO")
@Data
public class RoomTypePageReqVO extends PageParam {

    @Schema(description = "所属门店", requiredMode = Schema.RequiredMode.REQUIRED, example = "14298")
    @NotNull(message = "所属门店不能为空")
    private Long storeId;

    @Schema(description = "所属楼栋", example = "2273")
    private Long buildId;

    @Schema(description = "名称", example = "豪华大床房")
    private String name;

    @Schema(description = "房型编码")
    private String code;

    @Schema(description = "床位数", example = "2")
    private Integer bedCount;

    @Schema(description = "面积")
    private Integer area;

    @Schema(description = "最大入住人数")
    private String maxPeople;

    @Schema(description = "描述")
    private String description;

    @Schema(description = "删除标志（0代表存在 2代表删除）")
    private String delFlag;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创建时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "备注")
    private String remark;

}