package com.nexloko.lkl.module.infra.controller.admin.file.vo.file;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class FilePresignedUrlRespVO {

    @Schema(description = "文件客户端编码", example = "prod-oss")
    private String clientCode;

    @Schema(description = "文件路径", example = "image/20260321/test_1711111111111.png")
    private String path;

    @Schema(description = "上传地址")
    private String uploadUrl;

    @Schema(description = "访问地址")
    private String url;
}