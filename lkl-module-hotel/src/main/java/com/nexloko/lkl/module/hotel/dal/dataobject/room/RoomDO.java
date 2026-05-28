package com.nexloko.lkl.module.hotel.dal.dataobject.room;

import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 房间 DO
 *
 * @author jack
 */
@TableName("h_room")
@KeySequence("h_room_seq") 
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoomDO extends BaseDO {

    /**
     * id
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 所属门店
     */
    @TableField("store_id")
    private Long storeId;

    /**
     * 名称
     */
    @TableField("name")
    private String name;

    /**
     * 所属建筑
     */
    @TableField("build_id")
    private Long buildId;

    /**
     * 所属楼层
     */
    @TableField("floor_id")
    private Long floorId;

    /**
     * 房间类型
     */
    @TableField("type_id")
    private Long typeId;

    /**
     * 房间序号
     */
    @TableField("num")
    private String num;

    /**
     * 房间号
     */
    @TableField("nickNum")
    private String nickNum;

    /**
     * 房间状态(启停状态: 0停用 1启用 )
     */
    @TableField("status")
    private String status;

    /**
     * 门锁ID
     */
    @TableField("device_id")
    private String deviceId;

    /**
     * 干净房，脏房
     */
    @TableField("clean_state")
    private String cleanState;

    /**
     * 入住状态 0:未知 1:入住中 2:空房
     * 这里不能用 Boolean，因为有 0/1/2 三种状态
     */
    @TableField("live_status")
    private Integer liveStatus;


    /**
     * 创建时间
     */
    @TableField("create_time")
    private LocalDateTime createTime;


    /**
     * 更新时间
     */
    @TableField("update_time")
    private LocalDateTime updateTime;

    /**
     * 备注
     */
    @TableField("remark")
    private String remark;

    /**
     * 设备消息id（自增）
     */
    @TableField("deviceNumber")
    private String deviceNumber;

    /**
     * wifi名称
     */
    @TableField("wifiName")
    private String wifiName;

    /**
     * Wi-Fi密码
     */
    @TableField("wifiPwd")
    private String wifiPwd;

    /**
     * 类型（0=正常房间，1=公用房间）
     */
    @TableField("type")
    private Integer type;

    /**
     * 基准id
     */
    @TableField("baseId")
    private String baseId;

    /**
     * 物业编号
     */
    @TableField("tenant_id")
    private Long tenantId;

    /**
     * 是否删除
     */
    @TableField("deleted")
    private Boolean deleted;

    /**
     * 门锁电量
     */
    @TableField("power")
    private  String  power;


}