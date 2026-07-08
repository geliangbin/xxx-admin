package com.nexloko.lkl.module.hotel.controller.app.room.vo;


import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Date;


@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@TableName("h_room")
public class Room {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id = null;

    @TableField(value = "store_id")
    private Long storeId = null;

    @TableField(value = "name")
    private String name = null;

    @TableField(value = "build_id")
    private Long buildId = null;

    @TableField(value = "floor_id")
    private Long floorId = null;


    @TableField(value = "deleted")
    private Integer deleted;



    @TableField(value = "type_id")
    private Long typeId = null;

    @TableField(value = "num")
    private Long num = null;

    @TableField(value = "nickNum")
    private String nickNum = null;

    @TableField(value = "status")
    private Long status = null;
    /**
     * 兼容旧前端/小程序请求字段。
     *
     * 注意：
     * 1. h_room 表中已经删除 device_id 字段
     * 2. 这里不能映射数据库字段
     * 3. 只用于接收前端传入的设备 MAC
     */
    @TableField(exist = false)
    private String deviceId = null;

    @TableField(value = "clean_state")
    private String cleanState = null;

    @TableField(value = "live_status")
    private String liveStatus = null;

    /**
     * 类型：0=正常房间，1=公用房间。
     */
    @TableField(value = "type")
    private Integer type = null;



    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @TableField(value = "create_time")
    private Date createTime;


    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @TableField(value = "update_time")
    private Date updateTime;

    @TableField(value = "remark")
    private String remark = null;

    //设备消息id（自增）
    @TableField(value = "deviceNumber")
    private String deviceNumber = null;

    @TableField(value = "wifiName")
    private String wifiName = null;

    @TableField(value = "wifiPwd")
    private String wifiPwd = null;


    @TableField(exist = false)
    private String cmd;

    @TableField(exist = false)
    private String floor = null;

    @TableField(exist = false)
    private String build = null;

    @TableField(exist = false)
    private String phone = null;

}
