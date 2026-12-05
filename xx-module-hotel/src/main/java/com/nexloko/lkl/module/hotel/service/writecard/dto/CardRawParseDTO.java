package com.nexloko.lkl.module.hotel.service.writecard.dto;

import lombok.Data;

/**
 * 卡片原始指令解析结果
 */
@Data
public class CardRawParseDTO {

    /**
     * 卡片基准ID
     */
    private String cardBaseId;

    /**
     * 卡片有效期原始十六进制时间
     */
    private String cardUtcTimeStr;

    /**
     * 发生时间原始十六进制时间
     */
    private String utcTimeStr;

    /**
     * 电量十六进制
     */
    private String powerHex;

    /**
     * 电量十进制
     */
    private Integer powerDecimal;

    /**
     * 执行结果
     */
    private String executeResult;

    /**
     * 门锁状态
     */
    private String lockStatus;

    /**
     * 门锁基准ID
     */
    private String baseId;

    /**
     * 楼栋编码，十六进制
     */
    private String buildCode;

    /**
     * 楼层编码，十六进制
     */
    private String floorCode;

    /**
     * 房间编码
     */
    private String roomCode;

    /**
     * 扇区
     */
    private String sector;

    /**
     * 门锁 MAC
     */
    private String roomMac;

    /**
     * 卡片写入内容中的楼栋 bit 掩码。
     *
     * <p>A4 写卡内容字段，和后台楼栋 bitNumber / code 做一一映射。</p>
     */
    private String cardBuildMask;

    /**
     * 卡片写入内容中的楼层 bit 掩码。
     *
     * <p>A4 写卡内容字段，和后台楼层 bitNumber 做一一映射。</p>
     */
    private String cardFloorMask;

    /**
     * 卡片写入内容中的功能模式：03 应急，04 普通。
     */
    private String functionMode;

    /**
     * 读卡指令中的卡类型编码：
     *
     * C1 制作房卡
     * C2 楼层卡
     * C3 楼栋卡
     * C4 通卡
     * CB 离线制作房卡
     * CC 多卡开门
     * CD 临时制卡
     */
    private String cardTypeCode;


    /**
     * 便建者
     */
    private String  creator;


    /**
     * 更新者
     */
    private  String  updater;
}