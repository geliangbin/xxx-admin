package com.nexloko.lkl.module.hotel.controller.app.device.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.util.List;

@Data
@Schema(description = "小程序拍照识别MAC批量绑定请求")
public class DeviceBatchBindReqVO {

    @Schema(description = "门店ID", required = true)
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "房间ID", required = true)
    @NotNull(message = "房间ID不能为空")
    private Long roomId;

    @Schema(description = "识别出的MAC列表（原始值，后端统一规范化）", required = true)
    @NotEmpty(message = "MAC列表不能为空")
    private List<String> macs;

    @Schema(description = "是否允许对已绑定且有原门店权限的设备换绑（需前端二次确认）", example = "false")
    private Boolean allowRebind;
}
