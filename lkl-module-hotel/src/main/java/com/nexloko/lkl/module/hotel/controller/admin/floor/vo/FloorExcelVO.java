package com.nexloko.lkl.module.hotel.controller.admin.floor.vo;

import cn.idev.excel.annotation.ExcelProperty;
import lombok.Data;

@Data
public class FloorExcelVO {

    @ExcelProperty("楼层ID")
    private Long id;

    @ExcelProperty("唯一编码")
    private String code;

    @ExcelProperty("门店ID")
    private Long storeId;

    @ExcelProperty("楼栋ID")
    private Long buildId;

    @ExcelProperty("楼栋名称")
    private String buildName;

    @ExcelProperty("楼层号")
    private Integer floorNumber;

    @ExcelProperty("楼层映射编号")
    private String bitNumber;

    @ExcelProperty("楼层名称")
    private String name;

    @ExcelProperty("描述")
    private String description;

    @ExcelProperty("备注")
    private String remark;
}