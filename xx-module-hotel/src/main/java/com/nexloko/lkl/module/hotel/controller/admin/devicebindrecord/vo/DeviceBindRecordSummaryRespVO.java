package com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 设备绑定记录外层汇总 VO。
 *
 * <p>一个设备 MAC 只返回一行，且这里只汇总 ROOM 设备归属流转。
 * GATEWAY 网关-子设备拓扑动作不参与外层最近动作、动作数和排序。</p>
 */
@Schema(description = "管理后台 - 设备绑定记录设备级汇总 Response VO")
@Data
@EqualsAndHashCode(callSuper = true)
public class DeviceBindRecordSummaryRespVO extends DeviceBindRecordRespVO {

    @Schema(description = "设备稳定分组键：优先标准化 MAC，无 MAC 时回退 ID:<deviceId>")
    private String deviceKey;

    @Schema(description = "当前筛选条件命中的设备流转动作数量")
    private Long actionCount;

    @Schema(description = "当前筛选条件命中的 ROOM 设备流转动作数量")
    private Long roomActionCount;

    @Schema(description = "兼容字段；设备流转汇总固定为 0，网关拓扑请使用独立详情接口")
    private Long gatewayActionCount;

    @Schema(description = "当前筛选条件命中的最早动作时间")
    private LocalDateTime firstActionTime;

    @Schema(description = "当前筛选条件命中的最近动作时间")
    private LocalDateTime lastActionTime;

    @Schema(description = "用于关联最近一条审计记录")
    private Long latestRecordId;
}
