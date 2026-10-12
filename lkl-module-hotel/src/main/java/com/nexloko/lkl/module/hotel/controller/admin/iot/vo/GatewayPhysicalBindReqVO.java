package com.nexloko.lkl.module.hotel.controller.admin.iot.vo;

import lombok.Data;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.util.List;

/** 只接受正式业务设备ID；前端不得传入原始F0/04或伪造MQTT参数。 */
@Data
public class GatewayPhysicalBindReqVO {
    @NotNull(message = "网关设备ID必填")
    private Long gatewayDeviceId;
    @NotEmpty(message = "请选择门锁")
    @Size(max = 20, message = "每批最多20把门锁")
    private List<@NotNull Long> childDeviceIds;
}
