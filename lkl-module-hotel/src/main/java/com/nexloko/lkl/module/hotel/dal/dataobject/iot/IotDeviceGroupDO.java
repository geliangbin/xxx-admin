package com.nexloko.lkl.module.hotel.dal.dataobject.iot;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;

@TableName("iot_device_group")
@Data
@EqualsAndHashCode(callSuper = true)
public class IotDeviceGroupDO extends BaseDO {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String name;
    private Integer status;
    private String description;
}
