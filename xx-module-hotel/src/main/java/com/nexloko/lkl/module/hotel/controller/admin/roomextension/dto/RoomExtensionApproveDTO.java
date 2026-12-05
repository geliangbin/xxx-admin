package com.nexloko.lkl.module.hotel.controller.admin.roomextension.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;

/**
 * 续房申请完结 DTO
 */
@Data
public class RoomExtensionApproveDTO {

    /**
     * 续房申请 ID
     */
    @NotNull(message = "申请ID不能为空")
    private Long requestId;

    /**
     * 聊天消息 ID
     */
    @NotNull(message = "消息ID不能为空")
    private Long chatId;

    /**
     * 当前门店 ID
     *
     * 关键：
     * 后端更新申请表、消息表时，都必须带 storeId 条件，
     * 防止跨门店误更新数据。
     */
    @NotNull(message = "门店ID不能为空")
    private Long storeId;
}