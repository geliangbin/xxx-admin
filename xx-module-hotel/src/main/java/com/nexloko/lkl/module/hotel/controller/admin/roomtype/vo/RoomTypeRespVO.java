package com.nexloko.lkl.module.hotel.controller.admin.roomtype.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;
import cn.idev.excel.annotation.*;

@Schema(description = "管理后台 - 房型 Response VO")
@Data
@ExcelIgnoreUnannotated
public class RoomTypeRespVO {

    @Schema(description = "id", requiredMode = Schema.RequiredMode.REQUIRED, example = "25240")
    @ExcelProperty("id")
    private Long id;

    @Schema(description = "所属门店", example = "14298")
    @ExcelProperty("所属门店")
    private Long storeId;

    @Schema(description = "名称", example = "耐客斯")
    @ExcelProperty("名称")
    private String name;

    @Schema(description = "房间类型字典值")
    @ExcelProperty("房间类型")
    private String roomType;

    @Schema(description = "房型编码")
    @ExcelProperty("房型编码")
    private String code;

    @Schema(description = "床位数", example = "16411")
    @ExcelProperty("床位数")
    private Integer bedCount;

    @Schema(description = "面积")
    @ExcelProperty("面积")
    private Integer area;

    @Schema(description = "房间序号")
    @ExcelProperty("房间序号")
    private String maxPeople;

    @Schema(description = "描述", example = "你说的对")
    @ExcelProperty("描述")
    private String description;

    @Schema(description = "删除标志（0代表存在 2代表删除）")
    @ExcelProperty("删除标志（0代表存在 2代表删除）")
    private String delFlag;

    @Schema(description = "创建者")
    @ExcelProperty("创建者")
    private String createBy;

    @Schema(description = "创时间")
    @ExcelProperty("创时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者")
    @ExcelProperty("更新者")
    private String updateBy;

    @Schema(description = "备注", example = "随便")
    @ExcelProperty("备注")
    private String remark;

}
