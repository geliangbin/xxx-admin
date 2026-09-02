package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/** 网关批量绑定/解绑子设备。一次请求天然支持一对一和一对多。 */
@Data
public class IotGatewayBindReqVO {
    @NotEmpty(message = "子设备不能为空")
    private List<Long> subIds;

    @NotNull(message = "网关不能为空")
    private Long gatewayId;
}
