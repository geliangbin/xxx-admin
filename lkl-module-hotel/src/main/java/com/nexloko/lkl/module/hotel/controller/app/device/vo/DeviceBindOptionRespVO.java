package com.nexloko.lkl.module.hotel.controller.app.device.vo;

import com.nexloko.lkl.module.hotel.controller.admin.device.vo.DeviceRespVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Schema(description = "管理后台 - 设备绑定选项 Response VO")
@Data
public class DeviceBindOptionRespVO {

    @Schema(description = "可绑定设备列表（未绑定）", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<DeviceRespVO> availableDevices;

    @Schema(description = "已绑定设备列表", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<DeviceRespVO> boundDevices;
}