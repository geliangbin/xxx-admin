package com.nexloko.lkl.module.hotel.dal.dataobject.selfiot;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.time.LocalDateTime;

@TableName("h_self_iot_device_config")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class SelfIotDeviceConfigDO extends BaseDO {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private Long deviceId;
    private String deviceMac;
    private Long storeId;
    private Long roomId;
    private String configType;
    private String configJson;
    private Integer configVersion;
    private Integer applyStatus;
    private String lastCommandNo;
    private LocalDateTime lastApplyTime;
    private Boolean deleted;
}
