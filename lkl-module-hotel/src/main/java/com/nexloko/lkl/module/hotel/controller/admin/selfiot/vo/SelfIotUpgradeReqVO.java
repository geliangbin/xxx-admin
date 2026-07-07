package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import lombok.Data;

import javax.validation.constraints.NotNull;

@Data
public class SelfIotUpgradeReqVO {
    @NotNull private Long bindId;
    @NotNull private Long firmwareId;
    /** gateway=网关远程升级；mobile_ble=手机蓝牙辅助升级；manual=只记录人工升级 */
    private String upgradeMode = "gateway";
}
