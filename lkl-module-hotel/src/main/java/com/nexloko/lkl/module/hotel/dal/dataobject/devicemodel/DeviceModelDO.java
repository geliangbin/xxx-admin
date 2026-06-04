package com.nexloko.lkl.module.hotel.dal.dataobject.devicemodel;

import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;

/**
 * 设备型号 DO
 *
 * @author 耐克斯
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

    /**
     * 主键ID
     */
    @TableId
    private Long id;
    /**
     * 产品名称，例如：门锁、取电开关、网关、发卡器
     */
    private String productName;
    /**
     * 设备类型：1门锁，2干接点模块，3门锁模块，4取电开关，5蓝牙485模块，6发卡器，7网关，8梯禁，9门禁
     */
    private Integer deviceType;
    /**
     * 协议版本，例如：20
     */
    private String protocolVersion;
    /**
     * 硬件版本，例如：01、02、03、A1、A2、10、50
     */
    private String hardwareVersion;
    /**
     * 硬件配置说明
     */
    private String hardwareConfig;
    /**
     * 功能描述
     */
    private String functionDesc;
    /**
     * 状态：0禁用，1启用
     */
    private Integer status;
    /**
     * 备注
     */
    private String remark;


}