package com.nexloko.lkl.module.hotel.controller.app.card.vo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Date;

@Schema(description = "企业端-制卡/续卡")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RoomExtension {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id = null;

    //类型（1=续住，2=预约清洁，3=换房,4=送物）
    private Integer type = null;

    @TableField(value = "store_id")
    private Long storeId = null;

    @TableField(value = "order_id")
    private Long orderId = null;

    @TableField(value = "room_id")
    private Long roomId = null;

    @TableField(value = "submitPhone")
    private String submitPhone = null;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date beginTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date endTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date extendStayTime;

    @TableField(value = "remark")
    private String remark = null;

    @TableField(value = "status")
    private Integer status = null;

    @TableField(value = "updateBy")
    private String updateBy = null;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @TableField(value = "update_Time")
    private Date updateTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date createTime;

    //这个字段换房需要用到
    private String reason = null;

    private Long billId;


    private String cardNumber;

    private String cmd;

    private Integer deleted;

    @Schema(description = "卡类型：房卡、楼层卡、楼栋卡、通卡", example = "ROOM_CARD")
    private String cardType;

    @Schema(description = "功能模式: 03-房卡应急, 04-房卡普通, 05-楼层普通, 06-楼层应急, 07-楼栋普通, 08-楼栋应急, 09-通卡应急, 0A-通卡普通", example = "04")
    private String functionMode;

    @Schema(description = "楼栋ID列表：楼栋卡传 buildId,buildId；楼层卡可不传，后端会根据 floor=buildId-floorId 计算协议bit", example = "12,13")
    private String building;

    @Schema(description = "楼层ID映射：楼层卡传 buildId-floorId,buildId-floorId，后端根据 h_build/h_floor.bit_number 计算 A4 bit 掩码", example = "12-101,12-102")
    private String floor;

    @Schema(description = "基准ID已废弃，后端统一从门店写卡配置 baseIdCustomer/baseIdFloor/baseIdBuild/baseIdGeneral 获取", example = "69B12575")
    private String baseId;

    @Schema(description = "有效期秒数（默认86400秒=24小时）", example = "86400")
    private Integer validSeconds;

    @Schema(description = "读卡扇区（默认05）", example = "05")
    private String sector;

    @Schema(description = "有效期字符串（格式：yyyy-MM-dd HH:mm:ss，优先级高于validSeconds）", example = "2026-08-06 14:00:00")
    private String validTimeStr;


}