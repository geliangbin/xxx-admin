package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import lombok.Data;
@Data public class IotDeviceMessagePageReqVO extends PageParam {
    private Long deviceId;
    private String method;
    private Boolean upstream;
}
