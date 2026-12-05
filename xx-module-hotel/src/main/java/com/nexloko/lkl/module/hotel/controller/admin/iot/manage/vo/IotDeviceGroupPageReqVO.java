package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import lombok.Data;
@Data public class IotDeviceGroupPageReqVO extends PageParam {
    private String name;
    private Integer status;
}
