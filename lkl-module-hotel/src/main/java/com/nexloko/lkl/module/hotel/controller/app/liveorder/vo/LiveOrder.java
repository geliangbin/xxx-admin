package com.nexloko.lkl.module.hotel.controller.app.liveorder.vo;

import com.baomidou.mybatisplus.annotation.TableField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Date;

@Schema(description = "企业端 - 入住")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LiveOrder {

    private Long id = null;

    private Long storeId = null;

    private Long roomId = null;

    private Integer status = null;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm", timezone = "GMT+8")
    private Date liveInAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm", timezone = "GMT+8")
    private Date liveOutAt;


    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date createTime;


    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date updateTime;

    @TableField(value = "remark")
    private String remark = null;

//
//    private Guests guests;
//
//    private Room room;
//
//    private Store store;

    /**
     * 兼容小程序旧字段：门店编码。
     * 正常来源是 h_store.code。
     */
    private String storeCode;

    /**
     * 兼容小程序旧字段：门锁 MAC。
     * 正常来源是 h_room_device_bind.device_mac，不再来源于 h_room.device_id。
     */
    private String deviceMac;

    /**
     * 兼容小程序旧字段：device。
     */
    private String device;

    private Integer deleted;

}
