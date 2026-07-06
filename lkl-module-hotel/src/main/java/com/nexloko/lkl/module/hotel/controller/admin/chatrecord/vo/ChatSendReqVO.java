package com.nexloko.lkl.module.hotel.controller.admin.chatrecord.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;

@Data
@Schema(description = "管理后台 - 前台发送消息 Request VO")
public class ChatSendReqVO {

    @Schema(description = "酒店ID（新参数）", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long storeId;


    @Schema(description = "订单ID", example = "1001")
    private Long orderId;

    @Schema(description = "房间ID", example = "2001")
    private Long roomId;

    @Schema(description = "工单ID", example = "3001")
    private Long requestId;

    @Schema(description = "手机号", requiredMode = Schema.RequiredMode.REQUIRED, example = "13800138000")
    @NotBlank(message = "手机号不能为空")
    private String phone;

    @Schema(description = "发送方类型（默认前台=0）", example = "0")
    private Integer type;

    @Schema(description = "消息内容；文本消息必填，图片消息建议传 [图片] + 图片名称作为会话预览", example = "您好，请问还需要续住吗？")
    private String text;

    @Schema(description = "消息类型（0文本，1工单，2文件历史兼容不再开放发送，3图片）", example = "0")
    private Integer messageType;

    @Schema(description = "快捷图片ID。messageType=3 时建议必传，后端会按 storeId 校验图片归属，避免跨酒店误发", example = "1")
    private Long quickImageId;

    @Schema(description = "扩展参数。普通前端无需手写，选择快捷图片后由前端/后端生成", example = "{\"fileUrl\":\"xxx\"}")
    private String arguments;

    @Schema(description = "扩展字段", example = "[]")
    private String contentArr1;

    public Long resolveStoreId() {
        return storeId;
    }
}