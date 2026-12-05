package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import lombok.Data;

import javax.validation.constraints.NotNull;

@Data
public class SelfIotUnbindReqVO {
    @NotNull private Long bindId;
    /** 可选，传了就必须和绑定关系门店一致，避免跨门店误操作。 */
    private Long storeId;
    /** true=解绑后给网关/设备发解除绑定命令；false=只解除后台绑定 */
    private Boolean sendCommand = true;
    /**
     * 兼容旧前端字段。现逻辑已禁止“网关联动解绑子设备”，该字段不再生效。
     * 正确流程：先解绑子设备，子设备清空后才能解绑网关。
     */
    private Boolean forceUnbindChildren = false;
    private String remark;
}
