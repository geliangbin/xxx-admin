package com.nexloko.lkl.module.hotel.controller.admin.chatquickimage.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 酒店客服快捷图片新增/修改 Request VO")
@Data
public class ChatQuickImageSaveReqVO {

    @Schema(description = "主键 ID，修改时必填", example = "1")
    private Long id;

    @Schema(description = "所属门店 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1001")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "图片名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "酒店收款二维码")
    @NotBlank(message = "图片名称不能为空")
    private String name;

    @Schema(description = "图片类型：payment=收款码 parking=停车码 poster=宣传图 service=客服二维码 other=其他", requiredMode = Schema.RequiredMode.REQUIRED, example = "payment")
    @NotBlank(message = "图片类型不能为空")
    private String imageType;

    @Schema(description = "图片地址", requiredMode = Schema.RequiredMode.REQUIRED, example = "https://xxx/pay.png")
    @NotBlank(message = "图片地址不能为空")
    private String imageUrl;

    @Schema(description = "文件名", example = "pay.png")
    private String fileName;

    @Schema(description = "排序，越小越靠前", example = "10")
    private Integer sort;

    @Schema(description = "状态：0=启用，1=停用", example = "0")
    private Integer status;

    @Schema(description = "备注", example = "用于客服发送收款码")
    private String remark;
}
