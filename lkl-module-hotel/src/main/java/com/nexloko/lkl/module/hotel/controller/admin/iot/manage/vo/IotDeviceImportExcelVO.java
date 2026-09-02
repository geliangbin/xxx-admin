package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import cn.idev.excel.annotation.ExcelProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IotDeviceImportExcelVO {
    @ExcelProperty("ProductKey") private String productKey;
    @ExcelProperty("设备MAC") private String deviceMac;
    @ExcelProperty("设备名称") private String deviceName;
    @ExcelProperty("设备SN") private String serialNumber;
    @ExcelProperty("备注名称") private String nickname;
}
