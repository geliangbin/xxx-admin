package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.util.Map;

@Data
public class SelfIotControlReqVO {
    @NotNull private Long storeId;
    @NotNull private Long roomId;
    @NotNull private Long bindId;
    @NotBlank private String action;
    private Map<String, Object> payload;
    private Integer expireSeconds = 30;
}
