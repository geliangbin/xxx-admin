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

    /**
     * 兼容旧前端字段：主门锁 MAC。
     *
     * 注意：h_room.device_id 已删除，本字段不再映射数据库字段，
     * 只用于接口返回和临时兼容旧代码。真实绑定关系请查 h_room_device_bind。
     */
    @TableField(exist = false)
    private String deviceId;

    /** 主门锁绑定关系 ID，对应 h_room_device_bind.id */
    @TableField(exist = false)
    private Long masterLockBindId;

    /** 主门锁设备管理表 ID，对应 h_device.id */
    @TableField(exist = false)
    private Long masterLockDeviceId;

    /** 主门锁 MAC，对应 h_room_device_bind.device_mac */
    @TableField(exist = false)
    private String masterLockDeviceMac;

    /** 是否已绑定主门锁 */
    @TableField(exist = false)
    private Boolean hasMasterLock;



    /**
     * 翼数房间UUID，对应对方开放平台 room_uuid。
     */
    @TableField("beancomm_room_uuid")
    private String beancommRoomUuid;

    /**
     * 翼数房号。
     */
    @TableField("beancomm_room_no")
    private String beancommRoomNo;

    /**
     * 翼数房间名称。
     */
    @TableField("beancomm_room_name")
    private String beancommRoomName;

    /**
     * 翼数楼层编号/楼层值。
     */
    @TableField("beancomm_floor_no")
    private String beancommFloorNo;

    /**
     * 翼数楼层名称。
     */
    @TableField("beancomm_floor_name")
    private String beancommFloorName;

    /**
     * 翼数房间匹配状态：0未匹配 1已匹配 2未找到 3冲突。
     */
    @TableField("beancomm_match_status")
    private Integer beancommMatchStatus;

    /**
     * 翼数房间匹配信息。
     */
    @TableField("beancomm_match_msg")
    private String beancommMatchMsg;

    /**
     * 翼数房间最近同步时间。
     */
    @TableField("beancomm_sync_time")
    private LocalDateTime beancommSyncTime;

}