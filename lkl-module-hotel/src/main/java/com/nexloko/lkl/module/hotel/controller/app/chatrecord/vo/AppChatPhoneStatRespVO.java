package com.nexloko.lkl.module.hotel.controller.app.chatrecord.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Schema(description = "企业端小程序 - 聊天会话统计 Response VO")
public class AppChatPhoneStatRespVO {

    @Schema(description = "手机号", example = "13800138000")
    private String phone;

    @Schema(description = "消息总数", example = "12")
    private Integer totalMessageCount;

    @Schema(description = "未读数量", example = "3")
    private Integer unreadCount;

    @Schema(description = "最后消息时间")
    private LocalDateTime lastMessageTime;

    @Schema(description = "昵称")
    private String nickName;

    @Schema(description = "用户名")
    private String userName;
}