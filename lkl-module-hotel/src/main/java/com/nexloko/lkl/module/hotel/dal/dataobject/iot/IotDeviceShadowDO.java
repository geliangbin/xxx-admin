package com.nexloko.lkl.module.hotel.dal.dataobject.iot;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@TableName("iot_device_shadow")
@Data
@EqualsAndHashCode(callSuper = true)
public class IotDeviceShadowDO extends BaseDO {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private Long deviceId;
    private String reportedJson;
    private String desiredJson;
    private Long version;
    private LocalDateTime lastReportTime;
    private LocalDateTime lastDesiredTime;
}
