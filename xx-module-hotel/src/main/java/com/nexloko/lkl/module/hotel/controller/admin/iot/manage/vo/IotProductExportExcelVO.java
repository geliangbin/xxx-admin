package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/** 产品管理导出 Excel。 */
@Data
@ExcelIgnoreUnannotated
public class IotProductExportExcelVO {

    @ExcelProperty("产品名称")
    private String name;

    @ExcelProperty("ProductKey")
    private String productKey;

    @ExcelProperty("产品分类")
    private String categoryName;

    @ExcelProperty("设备型号")
    private String modelName;

    @ExcelProperty("设备类型")
    private String deviceType;

    @ExcelProperty("设备数量")
    private Long deviceCount;

    @ExcelProperty("状态")
    private String status;

    @ExcelProperty("创建时间")
    private LocalDateTime createTime;

    public static IotProductExportExcelVO from(IotProductRespVO source) {
        IotProductExportExcelVO target = new IotProductExportExcelVO();
        target.setName(source.getName());
        target.setProductKey(source.getProductKey());
        target.setCategoryName(source.getCategoryName());
        target.setModelName(source.getModelName());
        target.setDeviceType(source.getDeviceTypeName());
        target.setDeviceCount(source.getDeviceCount());
        target.setStatus(Integer.valueOf(1).equals(source.getStatus()) ? "启用" : "禁用");
        target.setCreateTime(source.getCreateTime());
        return target;
    }
}
