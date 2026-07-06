package com.nexloko.lkl.module.hotel.controller.admin.chatquickimage.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 酒店客服快捷图片列表 Request VO")
@Data
public class ChatQuickImageListReqVO {

    @Schema(description = "所属门店 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1001")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "图片类型：payment=收款码 parking=停车码 poster=宣传图 service=客服二维码 other=其他", example = "payment")
    private String imageType;

    @Schema(description = "状态：0=启用，1=停用", example = "0")
    private Integer status;

    @Schema(description = "关键词：名称、文件名、备注", example = "收款")
    private String keyword;
}
