package com.nexloko.lkl.module.hotel.controller.admin.log.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import cn.idev.excel.annotation.format.DateTimeFormat;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 日志记录 Response VO")
@Data
@ExcelIgnoreUnannotated
public class LogRespVO {

    @Schema(description = "MongoDB 文档 ID，id 为空时用于前端 row-key 兜底")
    private String mongoId;

    @Schema(description = "序号", requiredMode = Schema.RequiredMode.REQUIRED, example = "23694")
    @ExcelProperty("序号")
    private Long id;

    @Schema(description = "酒店id", example = "1755")
    @ExcelProperty("酒店id")
    private Long storeId;

    @Schema(description = "设备id", example = "17388")
    @ExcelProperty("设备id")
    private Long deviceId;

    @Schema(description = "房间号")
    @ExcelProperty("房间号")
    private String room;

    @Schema(description = "类型（1=后台生成，2=设备回调）", example = "1")
    @ExcelProperty("类型（1=后台生成，2=设备回调）")
    private Integer type;

    @Schema(description = "日志信息")
    @ExcelProperty("日志信息")
    private String contentStr;

    @Schema(description = "命令头")
    @ExcelProperty("命令头")
    private String cmd;

    @Schema(description = "下发指令头")
    @ExcelProperty("下发指令头")
    private String sendCmd;

    @Schema(description = "消息id", example = "12270")
    @ExcelProperty("消息id")
    private String messageId;

    @Schema(description = "日志场景")
    @ExcelProperty("日志场景")
    private String logScene;

    @Schema(description = "平台来源：C_CLIENT=C端小程序，BEANCOMM=RCU网关，FACTORY_TEST=工厂测试")
    @ExcelProperty("平台来源")
    private String platformSource;

    @Schema(description = "数据来源")
    @ExcelProperty("数据来源")
    private String source;

    @Schema(description = "执行结果")
    @ExcelProperty("执行结果")
    private String executeResult;

    @Schema(description = "电量")
    @ExcelProperty("电量")
    private String power;

    @Schema(description = "固件版本")
    @ExcelProperty("固件版本")
    private String version;

    @Schema(description = "上报时间 / 历史兼容字段")
    @ExcelProperty("上报时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @DateTimeFormat("yyyy-MM-dd HH:mm:ss")
    private LocalDateTime sendTime;

    @Schema(description = "门锁发生时间")
    @ExcelProperty("门锁发生时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @DateTimeFormat("yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lockEventTime;

    @Schema(description = "设备mac")
    @ExcelProperty("设备mac")
    private String deviceMac;

    @Schema(description = "创建时间")
    @ExcelProperty("创建时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @DateTimeFormat("yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @Schema(description = "店标识", example = "30879")
    @ExcelProperty("店标识")
    private String storeCode;

    @Schema(description = "激活状态")
    @ExcelProperty("激活状态")
    private String activation;

    @Schema(description = "协议版本")
    @ExcelProperty("协议版本")
    private String protocol;

    @Schema(description = "硬件版本")
    @ExcelProperty("硬件版本")
    private String hardware;

    @Schema(description = "固件版本")
    @ExcelProperty("固件版本")
    private String firmware;

    @Schema(description = "读卡扇区")
    @ExcelProperty("读卡扇区")
    private String readCardRegion;

    @Schema(description = "校验位")
    @ExcelProperty("校验位")
    private String crc;

    @Schema(description = "存储历史当前块序号", example = "15289")
    @ExcelProperty("存储历史当前块序号")
    private String recordMessageId;

    @Schema(description = "楼栋")
    @ExcelProperty("楼栋")
    private String building;

    @Schema(description = "楼层")
    @ExcelProperty("楼层")
    private String floor;

    @Schema(description = "功能模式")
    @ExcelProperty("功能模式")
    private String functionMode;

    @Schema(description = "内容")
    @ExcelProperty("内容")
    private String content;

    @Schema(description = "基准id", example = "9286")
    @ExcelProperty("基准id")
    private String baseId;

    @Schema(description = "上次用户")
    @ExcelProperty("上次用户")
    private String phone;

    @Schema(description = "描述", example = "随便")
    @ExcelProperty("描述")
    private String description;

}