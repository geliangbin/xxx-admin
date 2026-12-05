package com.nexloko.lkl.module.hotel.controller.admin.chatquickimage.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 酒店客服快捷图片 Response VO")
@Data
public class ChatQuickImageRespVO {

    @Schema(description = "主键 ID", example = "1")
    private Long id;

    @Schema(description = "所属门店 ID", example = "1001")
    private Long storeId;

    @Schema(description = "图片名称", example = "酒店收款二维码")
    private String name;

    @Schema(description = "图片类型", example = "payment")
    private String imageType;

    @Schema(description = "图片地址")
    private String imageUrl;

    @Schema(description = "文件名", example = "pay.png")
    private String fileName;

    @Schema(description = "排序，越小越靠前", example = "10")
    private Integer sort;

    @Schema(description = "状态：0=启用，1=停用", example = "0")
    private Integer status;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "创建时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
