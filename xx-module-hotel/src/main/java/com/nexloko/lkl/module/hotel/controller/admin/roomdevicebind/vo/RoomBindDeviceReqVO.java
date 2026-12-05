package com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 房间绑定设备 Request VO")
@Data
public class RoomBindDeviceReqVO {

    @Schema(description = "房间ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "房间ID不能为空")
    private Long roomId;

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "设备MAC", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "设备MAC不能为空")
    private String deviceMac;

    @Schema(description = "绑定角色：MASTER_LOCK主门锁，POWER_SWITCH取电开关，GATEWAY网关")
    @NotBlank(message = "绑定角色不能为空")
    private String bindRole;

    @Schema(description = "同角色设备序号")
    private Integer positionNo = 1;

    @Schema(description = "是否主设备：0否，1是")
    private Integer primaryFlag = 0;

    @Schema(description = "是否允许换绑：true 时先解除原房间绑定，再绑定到当前房间")
    private Boolean forceRebind;

    @Schema(description = "备注")
    private String remark;
}