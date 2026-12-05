package com.nexloko.lkl.module.hotel.controller.app.device.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "单条MAC批量绑定结果")
public class DeviceBatchBindResultVO {

    @Schema(description = "规范化后的MAC")
    private String mac;

    @Schema(description = "是否绑定成功")
    private Boolean success;

    @Schema(description = "成功/失败原因文案")
    private String message;

    @Schema(description = "后端识别到的设备类型名，如 主门锁/干接点模块；未识别为 null")
    private String deviceTypeName;

    @Schema(description = "后端推导的角色 bindRole；未识别为 null")
    private String bindRole;

    @Schema(description = "是否已经绑定在其他房间/门店")
    private Boolean bound;

    @Schema(description = "是否需要用户确认换绑（已有绑定且当前账号有原门店权限）")
    private Boolean needRebind;

    @Schema(description = "是否因无原绑定门店权限而无法换绑")
    private Boolean permissionDenied;

    @Schema(description = "原绑定位置文案（无权限时不返回）")
    private String bindLocation;

    @Schema(description = "本次是否实际执行了换绑")
    private Boolean rebind;
}
