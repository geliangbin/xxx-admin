package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * OTA 升级请求。
 *
 * <p>设备管理是全局设备视角，OTA 不再依赖房间 bindId。优先使用 deviceId；
 * bindId 仅保留给旧页面/旧接口兼容。固件选择按运行环境隔离：
 * prod 仅允许最终 release；dev/test/stage 等非生产环境仅允许 test，并可由前端选择具体 test 版本。</p>
 */
@Data
public class SelfIotUpgradeReqVO {

    @Schema(description = "设备ID，设备管理OTA主入口使用", example = "1001")
    private Long deviceId;

    @Schema(description = "旧版房间绑定ID，仅兼容历史调用；新页面无需传", example = "2001")
    private Long bindId;

    @Schema(description = "目标固件版本记录ID；非生产环境必传，生产环境可省略并自动使用最新 release", example = "3001")
    private Long versionId;
}
