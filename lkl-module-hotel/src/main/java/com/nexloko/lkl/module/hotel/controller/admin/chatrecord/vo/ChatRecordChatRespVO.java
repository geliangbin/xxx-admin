package com.nexloko.lkl.module.hotel.controller.admin.chatrecord.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 待处理消息返回 VO
 */
@Data
@Schema(description = "管理后台 - 待处理消息 Response VO")
public class ChatRecordChatRespVO {

    @Schema(description = "聊天记录 ID")
    private Long id;

    @Schema(description = "关联请求 ID / 客需工单 ID")
    private Long requestId;

    @Schema(description = "旧字段 hotelId")
    private Long hotelId;

    @Schema(description = "门店 ID")
    private Long storeId;

    @Schema(description = "订单 ID")
    private Long orderId;

    /**
     * 发送方类型
     *
     * 0 = 前台发送
     * 1 = 客户发送
     */
    @Schema(description = "发送方类型：0 前台发送，1 客户发送")
    private Integer type;

    @Schema(description = "消息内容")
    private String text;

    @Schema(description = "创建人")
    private String creator;

    @Schema(description = "创建时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @Schema(description = "手机号")
    private String phone;

    @Schema(description = "更新人")
    private String updater;

    @Schema(description = "更新时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    @Schema(description = "扩展内容字段")
    private String contentArr1;

    /**
     * 消息状态
     *
     * 0 = 未读 / 未处理
     * 1 = 已读 / 已处理
     * 2 = 已拒绝
     */
    @Schema(description = "消息状态：0 未处理，1 已处理，2 已拒绝")
    private Integer status;

    /**
     * 消息类型
     *
     * 0 = 文本聊天
     * 1 = 工单
     * 2 = 文件
     * 3 = 图片
     */
    @Schema(description = "消息类型：0 文本，1 工单，2 文件，3 图片")
    private Integer messageType;

    @Schema(description = "参数 JSON")
    private String arguments;

    @Schema(description = "房间 ID")
    private Long roomId;

    @Schema(description = "订单号")
    private String orderCode;

    @Schema(description = "申请类型 / 工单类型")
    private Integer applyType;

    @Schema(description = "续住时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime extendStayTime;

    @Schema(description = "工单 ID")
    private Long workOrderId;

    @Schema(description = "房间号")
    private String nickNum;

    /**
     * 发票抬头 ID（仅 applyType=5 时有值）
     */
    @Schema(description = "发票抬头 ID")
    private Long companyId;

    /**
     * 发票抬头名称（仅 applyType=5 时有值）
     */
    @Schema(description = "发票抬头")
    private String companyName;

    /**
     * 税号（仅 applyType=5 时有值）
     */
    @Schema(description = "税号")
    private String taxNumber;

    /**
     * 公司地址（仅 applyType=5 时有值）
     */
    @Schema(description = "公司地址")
    private String companyAddress;

    /**
     * 公司电话（仅 applyType=5 时有值）
     */
    @Schema(description = "公司电话")
    private String companyPhone;

    /**
     * 开户银行（仅 applyType=5 时有值）
     */
    @Schema(description = "开户银行")
    private String bankName;

    /**
     * 银行账号（仅 applyType=5 时有值）
     */
    @Schema(description = "银行账号")
    private String bankCardNumber;

}