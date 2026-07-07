package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import lombok.Data;

import javax.validation.constraints.NotNull;

@Data
public class SelfIotUnbindReqVO {
    @NotNull private Long bindId;
    private Long storeId;
    /** true=解绑后给网关/设备发解除绑定命令；false=只解除后台绑定 */
    private Boolean sendCommand = true;
    /** 网关下面还有子设备时，默认不允许解绑；true=联动解绑子设备。 */
    private Boolean forceUnbindChildren = false;
    private String remark;
}
