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


}
