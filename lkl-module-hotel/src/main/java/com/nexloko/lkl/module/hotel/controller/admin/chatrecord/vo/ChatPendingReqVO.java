package com.nexloko.lkl.module.hotel.controller.admin.chatrecord.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * 待处理消息查询请求 VO
 */
@Data
@Schema(description = "管理后台 - 待处理消息查询 Request VO")
public class ChatPendingReqVO {

    /**
     * 门店 ID
     *
     * 这里对应旧 SQL 里的：
     * m.hotelId = #{storeId}
     */
    @Schema(description = "门店 ID", example = "36", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "门店 ID 不能为空")
    private Long storeId;

    /**
     * 消息状态
     *
     * 0 = 未读 / 未处理
     * 1 = 已读 / 已处理
     * 2 = 已拒绝
     */
    @Schema(description = "消息状态：0 未处理，1 已处理，2 已拒绝", example = "0")
    private Integer status;

    /**
     * 手机号
     */
    @Schema(description = "手机号，支持模糊查询", example = "138")
    private String phone;

    /**
     * 订单号
     */
    @Schema(description = "订单号，支持模糊查询", example = "DD202605130001")
    private String orderCode;

    /**
     * 订单 ID
     */
    @Schema(description = "订单 ID", example = "1001")
    private Long orderId;

    /**
     * 房间号 / 房间昵称
     */
    @Schema(description = "房间号，支持模糊查询", example = "808")
    private String nickNum;

    /**
     * 发送方类型
     *
     * 0 = 前台发送
     * 1 = 客户发送
     */
    @Schema(description = "发送方类型：0 前台发送，1 客户发送", example = "1")
    private Integer type;

    /**
     * 消息类型
     *
     * 0 = 文本聊天
     * 1 = 工单 / 客需
     * 2 = 文件
     * 3 = 图片
     */
    @Schema(description = "消息类型：0 文本，1 工单，2 文件，3 图片", example = "1")
    private Integer messageType;

    /**
     * 开始时间
     */
    @Schema(description = "开始时间", example = "2026-05-13 00:00:00")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    /**
     * 结束时间
     */
    @Schema(description = "结束时间", example = "2026-05-13 23:59:59")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

}