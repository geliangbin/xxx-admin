package com.nexloko.lkl.module.hotel.dal.dataobject.iot;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;

@TableName("iot_thing_model")
@Data
@EqualsAndHashCode(callSuper = true)
public class IotThingModelDO extends BaseDO {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String identifier;
    private String name;
    private String description;
    private Long productId;
    private String productKey;
    /** 1属性 2服务 3事件 */
    private Integer type;
    private String property;
    private String service;
    private String event;
}
