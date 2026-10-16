package com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind;

import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.*;

import java.time.LocalDateTime;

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
    @TableField(insertStrategy = FieldStrategy.ALWAYS, updateStrategy = FieldStrategy.NOT_NULL)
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
     * 设备管理表ID，对应 h_device.id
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
     * 网关位置：如"大堂"、"一楼"等
     */
    private String position;
    /**
     * 是否主设备：0否，1是
     */
    private Integer primaryFlag;

    /**
     * 匹配到的 h_device_model.id。
     */
    private Long modelId;

    /**
     * 子设备所属网关绑定ID；网关本身为空。
     */
    private Long gatewayBindId;

    /**
     * 子设备所属网关 h_device.id；网关本身为空。
     */
    private Long gatewayDeviceId;

    /**
     * 子设备所属网关MAC，统一大写无分隔符；网关本身为空。
     */
    private String gatewayMac;

    /**
     * 绑定来源：1自有后台，2翼数同步，3工厂导入，4历史迁移。
     */
    private Integer bindSource;

    /**
     * 控制通道：SELF_GATEWAY / BEANCOMM / MOBILE_BLE / MANUAL。
     */
    private String controlChannel;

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
     * 未删除状态下的设备ID，用于唯一索引。
     * MySQL 生成列，只读，禁止 MyBatis-Plus insert/update。
     */
    @TableField(value = "active_device_id", insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private Long activeDeviceId;
    /**
     * 未删除状态下的设备MAC，用于唯一索引。
     * MySQL 生成列，只读，禁止 MyBatis-Plus insert/update。
     */
    @TableField(value = "active_device_mac", insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private String activeDeviceMac;
    /**
     * 未删除状态下的房间ID，用于唯一索引。
     * MySQL 生成列，只读，禁止 MyBatis-Plus insert/update。
     */
    @TableField(value = "active_room_id", insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private Long activeRoomId;
    /**
     * 未删除状态下的绑定角色，用于唯一索引。
     * MySQL 生成列，只读，禁止 MyBatis-Plus insert/update。
     */
    @TableField(value = "active_bind_role", insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private String activeBindRole;
    /**
     * 未删除状态下的角色序号，用于唯一索引。
     * MySQL 生成列，只读，禁止 MyBatis-Plus insert/update。
     */
    @TableField(value = "active_position_no", insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private Integer activePositionNo;

    /**
     * 翼数设备MAC。
     */
    @TableField("beancomm_mac")
    private String beancommMac;

    /**
     * 翼数设备位置ID。
     */
    @TableField("beancomm_dloc_id")
    private Integer beancommDlocId;

    /**
     * 翼数设备类型，例如 plug_card。
     */
    @TableField("beancomm_device_type")
    private String beancommDeviceType;

    /**
     * 翼数设备名称。
     */
    @TableField("beancomm_device_name")
    private String beancommDeviceName;

    /**
     * 翼数设备短地址 naddr。
     */
    @TableField("beancomm_naddr")
    private Integer beancommNaddr;

    /**
     * 翼数开关路数，非开关设备通常为0。
     */
    @TableField("beancomm_switch_num")
    private Integer beancommSwitchNum;

    /**
     * 翼数在线状态。
     */
    @TableField("beancomm_online_status")
    private String beancommOnlineStatus;

    /**
     * 翼数最近状态JSON。
     */
    @TableField("beancomm_last_status")
    private String beancommLastStatus;

    /**
     * 翼数设备同步状态：0未同步 1已同步 2未找到 3冲突。
     */
    @TableField("beancomm_sync_status")
    private Integer beancommSyncStatus;

    /**
     * 翼数设备同步信息。
     */
    @TableField("beancomm_sync_msg")
    private String beancommSyncMsg;

    /**
     * 翼数设备原始JSON，方便排查字段映射。
     */
    @TableField("beancomm_raw_json")
    private String beancommRawJson;

    /**
     * 翼数设备最近同步时间。
     */
    @TableField("beancomm_sync_time")
    private LocalDateTime beancommSyncTime;

}