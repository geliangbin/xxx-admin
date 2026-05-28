package com.nexloko.lkl.module.infra.controller.admin.file.vo.file;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Data
public class FileCreateReqVO {

    @Schema(description = "文件客户端编码", requiredMode = Schema.RequiredMode.REQUIRED, example = "prod-oss")
    @NotBlank(message = "clientCode 不能为空")
    private String clientCode;

    @Schema(description = "文件名", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "name 不能为空")
    private String name;

    @Schema(description = "文件路径", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "path 不能为空")
    private String path;

    @Schema(description = "文件地址", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "url 不能为空")
    private String url;

    @Schema(description = "文件类型", example = "image/png")
    private String type;

    @Schema(description = "文件大小", example = "1024")
    @NotNull(message = "size 不能为空")
    private Long size;
}