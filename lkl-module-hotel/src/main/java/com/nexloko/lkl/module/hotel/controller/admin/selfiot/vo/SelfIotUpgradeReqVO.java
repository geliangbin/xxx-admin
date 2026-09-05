package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import lombok.Data;

import javax.validation.constraints.NotNull;

@Data
public class SelfIotUpgradeReqVO {
    @NotNull private Long bindId;
    @NotNull private Long firmwareId;
    /** 当前自有IoT OTA仅支持 gateway/mqtt；字段保留用于兼容现有 API，默认 gateway。 */
    private String upgradeMode = "gateway";
}
