package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import lombok.Data;

import java.time.LocalDateTime;

/** 设备管理导出 Excel。 */
@Data
@ExcelIgnoreUnannotated
public class IotDeviceExportExcelVO {

    @ExcelProperty("设备名称")
    private String deviceName;

    @ExcelProperty("MAC")
    private String deviceMac;

    @ExcelProperty("ProductKey")
    private String productKey;

    @ExcelProperty("产品")
    private String productName;

    /** 门锁/取电开关/网关等真实业务设备类型。 */
    @ExcelProperty("设备类型")
    private String deviceType;

    /** 直连/网关子设备/网关，属于连接拓扑形态，不再混叫“设备类型”。 */
    @ExcelProperty("连接形态")
    private String connectType;

    @ExcelProperty("所属门店")
    private String storeName;

    @ExcelProperty("房间")
    private String room;

    @ExcelProperty("上级网关")
    private String gatewayMac;

    @ExcelProperty("子设备数")
    private Integer subDeviceCount;

    @ExcelProperty("在线状态")
    private String state;

    @ExcelProperty("最后在线时间")
    private LocalDateTime onlineTime;

    @ExcelProperty("备注名称")
    private String nickname;

    public static IotDeviceExportExcelVO from(IotDeviceRespVO source) {
        IotDeviceExportExcelVO target = new IotDeviceExportExcelVO();
        target.setDeviceName(source.getDeviceName());
        target.setDeviceMac(source.getDeviceMac());
        target.setProductKey(source.getProductKey());
        target.setProductName(source.getProductName());
        target.setDeviceType(DeviceTypeEnum.ofType(source.getBusinessDeviceType()).getName());
        target.setConnectType(connectTypeName(source.getDeviceType()));
        target.setStoreName(source.getStoreName());
        target.setRoom(firstNotBlank(source.getRoomNickNum(), source.getRoomNum(), source.getRoomName()));
        target.setGatewayMac(source.getGatewayMac());
        target.setSubDeviceCount(source.getSubDeviceCount());
        target.setState(onlineStatusName(source.getOnlineStatus()));
        target.setOnlineTime(source.getOnlineTime());
        target.setNickname(source.getNickname());
        return target;
    }

    private static String connectTypeName(Integer value) {
        if (value == null) return "";
        switch (value) {
            case 0: return "直连/独立";
            case 1: return "网关子设备";
            case 2: return "网关";
            default: return String.valueOf(value);
        }
    }

    private static String onlineStatusName(Integer value) {
        return Integer.valueOf(1).equals(value) ? "在线" : "离线";
    }

    private static String firstNotBlank(String... values) {
        if (values == null) return "";
        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) return value.trim();
        }
        return "";
    }
}
