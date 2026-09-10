package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import lombok.Data;

/** 产品管理设备类型下拉项。 */
@Data
public class IotDeviceTypeRespVO {
    private Integer typeCode;
    private String typeName;
    private Integer deviceLevel;
    private Integer parentRequired;
    private Integer parentDeviceType;
    private Integer roomBindable;
    private String controlChannelDefault;
    private Boolean builtIn;
}
