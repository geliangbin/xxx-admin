package com.nexloko.lkl.module.openapi.controller.open.lock.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Schema(description = "OpenAPI - 门锁回包上报 Request VO")
@Data
public class LockNotifyReqVO {

    @Schema(description = "房间Id", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "房间Id不能为空")
    private Long roomId;

    @Schema(description = "门店Id", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long storeId;

    @Schema(description = "回包内容（十六进制字符串）", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "回包内容不能为空")
    private String content;
}