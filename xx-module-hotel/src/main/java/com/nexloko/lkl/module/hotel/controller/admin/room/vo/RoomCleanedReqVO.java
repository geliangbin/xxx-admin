package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Data
public class RoomCleanedReqVO {

    @NotNull(message = "房间ID不能为空")
    private Long roomId;

    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @NotBlank(message = "清洁状态不能为空")
    private String cleanState;
}