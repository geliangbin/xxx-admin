package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/**
 * 管理后台 - 房间导入 Excel VO
 *
 * 说明：
 * 1. 该 VO 对应 Excel 模板中的列，不直接对应 h_room 表结构
 * 2. Excel 中是“名称”导入，后续在 service 中转换成 storeId/buildId/floorId/typeId
 * 3. status、clean_state、tenant_id、deleted 等字段可在导入时走默认值
 *
 * @author 耐克斯
 */
@Data
@ExcelIgnoreUnannotated
@Schema(description = "管理后台 - 房间导入 Excel VO")
public class RoomImportExcelVO {

    @Schema(description = "门店名称", example = "南山汉庭酒店")
    @ExcelProperty("门店名称")
    @NotBlank(message = "门店名称不能为空")
    @Size(max = 100, message = "门店名称长度不能超过100个字符")
    private String storeName;

    @Schema(description = "所属楼栋", example = "1栋")
    @ExcelProperty("所属楼栋")
    @NotBlank(message = "所属楼栋不能为空")
    @Size(max = 50, message = "所属楼栋长度不能超过50个字符")
    private String buildName;

    @Schema(description = "所属楼层", example = "1楼")
    @ExcelProperty("所属楼层")
    @NotBlank(message = "所属楼层不能为空")
    @Size(max = 50, message = "所属楼层长度不能超过50个字符")
    private String floorName;

    @Schema(description = "房间类型", example = "单人间")
    @ExcelProperty("房间类型")
    @NotBlank(message = "房间类型不能为空")
    @Size(max = 50, message = "房间类型长度不能超过50个字符")
    private String typeName;

    @Schema(description = "房间号", example = "101")
    @ExcelProperty("房间号")
    @NotBlank(message = "房间号不能为空")
    @Size(max = 50, message = "房间号长度不能超过50个字符")
    private String num;

    @Schema(description = "房间别名", example = "101房")
    @ExcelProperty("房间别名")
    @NotBlank(message = "房间别名不能为空")
    @Size(max = 50, message = "房间别名长度不能超过50个字符")
    private String nickNum;

    @Schema(description = "绑定设备ID", example = "123456")
    @ExcelProperty("绑定设备ID")
    @Size(max = 50, message = "绑定设备ID长度不能超过50个字符")
    private String deviceId;
}