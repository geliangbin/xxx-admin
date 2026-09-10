package com.nexloko.lkl.module.hotel.dal.dataobject.iot;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import com.nexloko.lkl.framework.tenant.core.aop.TenantIgnore;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

/**
 * 设备类型主数据。
 *
 * <p>既有设备类型继续保留 1~9 的稳定编码；后续从产品管理中手动新增的设备类型，
 * 由数据库从 100 开始自动分配编码。业务表仍然保存整数 device_type，避免改动
 * h_device / h_device_model / iot_product 等既有协议和查询逻辑。</p>
 */
@TableName("h_device_type")
@TenantIgnore
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class IotDeviceTypeDO extends BaseDO {

    /** 设备类型编码。1~99 为系统保留，100+ 为自定义。 */
    @TableId(value = "type_code", type = IdType.AUTO)
    private Integer typeCode;

    /** 设备类型名称，例如：门锁、网关、摄像头。 */
    private String typeName;

    /** 设备层级：1主设备/网关，2子设备，3独立设备。 */
    private Integer deviceLevel;

    /** 是否必须绑定父设备：0否，1是。 */
    private Integer parentRequired;

    /** 父设备类型编码；当前房间子设备默认挂在 7=网关 下。 */
    private Integer parentDeviceType;

    /** 是否允许绑定房间：0否，1是。 */
    private Integer roomBindable;

    /** 默认控制通道：SELF_GATEWAY / BEANCOMM / MOBILE_BLE / MANUAL。 */
    private String controlChannelDefault;

    /** 是否系统内置：0否，1是。 */
    private Integer builtIn;

    /** 状态：0禁用，1启用。 */
    private Integer status;

    /** 排序值。 */
    private Integer sort;

    /** 备注。 */
    private String remark;
}
