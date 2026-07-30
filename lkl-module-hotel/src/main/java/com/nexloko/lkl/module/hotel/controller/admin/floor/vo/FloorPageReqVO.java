package com.nexloko.lkl.module.hotel.controller.admin.floor.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 楼层分页 Request VO")
@Data
public class FloorPageReqVO extends PageParam {

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    @NotNull(message = "请选择门店")
    private Long storeId;

    @Schema(description = "唯一编码，固定 6 位十进制数字", example = "004827")
    private String code;

    @Schema(description = "楼栋ID", example = "10")
    private Long buildId;

    @Schema(description = "楼层号", example = "3")
    private Integer floorNumber;

    @Schema(description = "楼层映射", example = "3")
    private String bitNumber;

    @Schema(description = "名称", example = "3楼")
    private String name;

    @Schema(description = "描述")
    private String description;

    @Schema(description = "删除标志")
    private String delFlag;

    @Schema(description = "创建者")
    private String createBy;

    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    @Schema(description = "创建时间")
    private LocalDateTime[] createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "房间号搜索关键词", example = "101")
    private String nickNum;
}