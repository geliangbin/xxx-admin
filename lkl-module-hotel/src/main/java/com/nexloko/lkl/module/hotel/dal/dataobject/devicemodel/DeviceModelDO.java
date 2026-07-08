package com.nexloko.lkl.module.hotel.dal.dataobject.devicemodel;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.*;

/**
 * 设备型号 DO。
 *
 * 说明：
 * 1. h_device_model 只描述“硬件型号能力”，不描述房间绑定角色；
 * 2. 主从关系使用 deviceLevel / parentRequired 表达，避免把“角色”概念放到型号表里造成误解；
 * 3. 绑定角色仍然只保留在 h_room_device_bind.bind_role，用于房间内的业务槽位。
 */
@TableName("h_device_model")
@KeySequence("h_device_model_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeviceModelDO extends BaseDO {

    /** 主键ID */
    @TableId
    private Long id;

    /** 产品名称，例如：门锁、取电开关、网关、发卡器 */
    private String productName;

    /** 设备类型：1门锁，2干接点模块，3门锁模块，4取电开关，5蓝牙485模块，6发卡器，7网关，8梯禁，9门禁 */
    private Integer deviceType;

    /** 协议版本，例如：20 */
    private String protocolVersion;

    /** 硬件版本，例如：01、02、03、A1、A2、10、50 */
    private String hardwareVersion;

    /**
     * 设备层级：
     * 1 主设备：网关；
     * 2 子设备：门锁、取电开关、门禁、梯禁等，必须挂在房间网关下面；
     * 3 独立设备：发卡器等，不参与房间网关绑定。
     */
    private Integer deviceLevel;

    /** 子设备是否必须绑定父设备：0否，1是 */
    private Integer parentRequired;

    /** 父设备类型。当前房间内父设备统一为 7=网关 */
    private Integer parentDeviceType;

    /** 是否允许绑定到房间：0否，1是。发卡器等独立设备不允许房间绑定 */
    private Integer roomBindable;

    /** 默认控制通道：SELF_GATEWAY / BEANCOMM / MOBILE_BLE / MANUAL */
    private String controlChannelDefault;

    /** 硬件配置说明 */
    private String hardwareConfig;

    /** 功能描述 */
    private String functionDesc;

    /** 状态：0禁用，1启用 */
    private Integer status;

    /** 备注 */
    private String remark;
}
