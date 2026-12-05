package com.nexloko.lkl.module.hotel.dal.dataobject.iot;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@TableName("iot_device_property_latest")
@Data
public class IotDevicePropertyLatestDO {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private Long deviceId;
    private Long productId;
    private String identifier;
    private String valueJson;
    private LocalDateTime reportTime;
    private String source;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
