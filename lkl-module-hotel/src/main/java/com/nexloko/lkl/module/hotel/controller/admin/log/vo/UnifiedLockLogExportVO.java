package com.nexloko.lkl.module.hotel.controller.admin.log.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import lombok.Data;

@Data
@ExcelIgnoreUnannotated
public class UnifiedLockLogExportVO {
    @ExcelProperty("方向")
    private String direction;
    @ExcelProperty("指令序号")
    private String messageId;
    @ExcelProperty("房间号")
    private String room;
    @ExcelProperty("设备 MAC")
    private String deviceMac;
    @ExcelProperty("记录时间")
    private String observedAt;
    @ExcelProperty("指令代码")
    private String commandCode;
    @ExcelProperty("指令名称")
    private String commandName;
    @ExcelProperty("配对状态")
    private String pairStatus;
    @ExcelProperty("执行结果")
    private String resultName;
    @ExcelProperty("结果码")
    private String resultCode;
    @ExcelProperty("原始报文")
    private String rawHex;
    @ExcelProperty("来源")
    private String sourceClient;
    @ExcelProperty("通道")
    private String transport;
    @ExcelProperty("MongoDB 主键 ID")
    private String mongoId;
    @ExcelProperty("关联编号")
    private String exchangeId;
    @ExcelProperty("扫描会话")
    private String scanSessionId;
    @ExcelProperty("入口")
    private String entrypoint;
    @ExcelProperty("协议版本")
    private String protocol;
    @ExcelProperty("固件版本")
    private String firmware;
    @ExcelProperty("硬件型号")
    private String hardware;
    @ExcelProperty("电量(%)")
    private Integer power;
    @ExcelProperty("RSSI (dBm)")
    private Integer rssi;
    @ExcelProperty("门店 ID")
    private Long storeId;
}
