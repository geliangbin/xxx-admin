package com.nexloko.lkl.module.hotel.controller.admin.log.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import lombok.Data;

@Data
@ExcelIgnoreUnannotated
public class UnifiedLockLogExportVO {
    @ExcelProperty("门店ID")
    private Long storeId;
    @ExcelProperty("房间")
    private String room;
    @ExcelProperty("门锁MAC")
    private String deviceMac;
    @ExcelProperty("类型")
    private String logKind;
    @ExcelProperty("来源")
    private String sourceClient;
    @ExcelProperty("传输")
    private String transport;
    @ExcelProperty("记录时间")
    private String observedAt;
    @ExcelProperty("关联编号")
    private String exchangeId;
    @ExcelProperty("配对状态")
    private String pairStatus;
    @ExcelProperty("下发指令")
    private String sendCode;
    @ExcelProperty("下发时间")
    private String sendTime;
    @ExcelProperty("下发原文")
    private String sendHex;
    @ExcelProperty("回包指令")
    private String replyCode;
    @ExcelProperty("回包时间")
    private String replyTime;
    @ExcelProperty("回包原文")
    private String replyHex;
    @ExcelProperty("其他关联回包")
    private String additionalReplies;
    @ExcelProperty("广播原文")
    private String broadcastHex;
    @ExcelProperty("固件")
    private String firmware;
    @ExcelProperty("硬件")
    private String hardware;
    @ExcelProperty("电量(%)")
    private Integer power;
    @ExcelProperty("RSSI")
    private Integer rssi;
}
