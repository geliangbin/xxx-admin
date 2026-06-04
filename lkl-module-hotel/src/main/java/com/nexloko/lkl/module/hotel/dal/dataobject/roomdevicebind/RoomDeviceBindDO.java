package com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind;

import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;

/**
 * 房间设备当前绑定 DO
 *
 * @author 耐克斯
 */
@TableName("h_room_device_bind")
@KeySequence("h_room_device_bind_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoomDeviceBindDO extends BaseDO {

    /**
     * 主键ID
     */
    @TableId
    private Long id;
    /**
     * 门店ID
     */
    private Long storeId;
    /**
     * 房间ID
     */
    private Long roomId;
    /**
     * 楼栋ID
     */
    private Long buildId;
    /**
     * 楼层ID
     */
    private Long floorId;
    /**
     * 设备主表ID，对应 h_device.id
     */
    private Long deviceId;
    /**
     * 设备MAC
     */
    private String deviceMac;
    /**
     * 设备SN
     */
    private String deviceSn;
    /**
     * 设备类型：1门锁，2干接点模块，3门锁模块，4取电开关，5蓝牙485模块，6发卡器，7网关，8梯禁，9门禁，99未知
     */
    private Integer deviceType;
    /**
     * 产品名称
     */
    private String productName;
    /**
     * 绑定角色：MASTER_LOCK主门锁，POWER_SWITCH取电开关，GATEWAY网关，ACCESS_CONTROL门禁，ELEVATOR梯禁，BLE_485蓝牙485模块，DRY_CONTACT干接点模块，DOOR_LOCK_MODULE门锁模块，OTHER其他
     */
    private String bindRole;
    /**
     * 同角色设备序号，例如取电开关1、取电开关2
     */
    private Integer positionNo;
    /**
     * 是否主设备：0否，1是
     */
    private Integer primaryFlag;
    /**
     * 绑定时间
     */
    private LocalDateTime bindTime;
    /**
     * 操作人ID
     */
    private Long operatorId;
    /**
     * 操作人名称
     */
    private String operatorName;
    /**
     * 操作人手机号
     */
    private String operatorPhone;
    /**
     * 备注
     */
    private String remark;
    /**
     * 未删除状态下的设备ID，用于唯一索引
     */
    private Long activeDeviceId;
    /**
     * 未删除状态下的设备MAC，用于唯一索引
     */
    private String activeDeviceMac;
    /**
     * 未删除状态下的房间ID，用于唯一索引
     */
    private Long activeRoomId;
    /**
     * 未删除状态下的绑定角色，用于唯一索引
     */
    private String activeBindRole;
    /**
     * 未删除状态下的角色序号，用于唯一索引
     */
    private Integer activePositionNo;


}