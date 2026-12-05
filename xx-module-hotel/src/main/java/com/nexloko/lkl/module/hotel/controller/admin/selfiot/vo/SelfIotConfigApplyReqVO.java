package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.util.Map;

@Data
public class SelfIotConfigApplyReqVO {
    @NotNull private Long bindId;
    @NotBlank private String configType;
    @NotNull private Map<String, Object> config;
    private Boolean sendNow = true;
}
