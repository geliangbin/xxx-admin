package com.nexloko.lkl.module.hotel.controller.app.iot.gateway.vo;

import lombok.Data;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.util.List;

@Data
public class AppGatewayPhysicalReqVO {
    @NotNull private Long storeId;
    @NotNull private Long gatewayDeviceId;
    @NotEmpty private List<Long> childDeviceIds;
}
