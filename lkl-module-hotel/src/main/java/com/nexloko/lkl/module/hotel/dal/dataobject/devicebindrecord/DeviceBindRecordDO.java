package com.nexloko.lkl.module.hotel.dal.dataobject.devicebindrecord;

import lombok.*;
import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;

/**
 * 设备绑定历史记录 DO
 *
 * @author 耐克斯
 */
@TableName("h_device_bind_record")
@KeySequence("h_device_bind_record_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeviceBindRecordDO extends BaseDO {

    /**
     * 主键ID
     */
    @TableId
    private Long id;
    /**
     * 设备ID
     */
    private Long deviceId;
    /**
     * 设备MAC
     */
    private String deviceMac;
    /**
     * 设备类型
     */
    private Integer deviceType;
    /**
     * 产品名称
     */
    private String productName;
    /**
     * 操作类型：1绑定，2解绑，3换绑
     */
    private Integer actionType;
    /**
     * 关系类型：ROOM 房间归属绑定；GATEWAY 子设备与上级网关绑定。
     */
    private String relationType;
    /**
     * 原绑定ID，换绑/解绑时记录旧 h_room_device_bind.id。
     */
    private Long oldBindId;

    /**
     * 新绑定ID，绑定/换绑时记录新 h_room_device_bind.id。
     */
    private Long newBindId;

    /**
     * 原门店ID
     */
    private Long oldStoreId;
    /**
     * 原房间ID
     */
    private Long oldRoomId;
    /**
     * 原楼栋ID
     */
    private Long oldBuildId;
    /**
     * 原楼层ID
     */
    private Long oldFloorId;
    /**
     * 新门店ID
     */
    private Long newStoreId;
    /**
     * 新房间ID
     */
    private Long newRoomId;
    /**
     * 新楼栋ID
     */
    private Long newBuildId;
    /**
     * 新楼层ID
     */
    private Long newFloorId;
    /**
     * 绑定角色，例如：ROOM_LOCK、GATEWAY、WATER_METER、ELECTRIC_METER
     */
    private String bindRole;
    /**
     * 设备位置序号
     */
    private Integer positionNo;
    /**
     * 网关位置名称，如"大堂"、"一楼"等
     */
    private String position;
    /**
     * 是否主设备：0否，1是
     */
    private Integer primaryFlag;

    /**
     * 本次绑定/解绑时关联的网关绑定ID。
     */
    private Long gatewayBindId;

    /**
     * 本次绑定/解绑时关联的网关设备ID。
     */
    private Long gatewayDeviceId;

    /**
     * 本次绑定/解绑时关联的网关MAC。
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

    /** 查询网关拓扑历史时由 SQL 计算，不落库。 */
    @TableField(exist = false)
    private Integer currentBindStatus;

}