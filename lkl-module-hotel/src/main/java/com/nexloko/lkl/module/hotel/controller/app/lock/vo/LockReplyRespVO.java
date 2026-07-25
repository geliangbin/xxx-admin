package com.nexloko.lkl.module.hotel.controller.app.lock.vo;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Schema(description = "企业端 - 门锁回包响应")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LockReplyRespVO {

    @Parameter(name = "resMsg", description = "响应消息", example = "执行成功")
    private String resMsg;

    @Parameter(name = "success", description = "是否成功", example = "true")
    private Boolean success;
}