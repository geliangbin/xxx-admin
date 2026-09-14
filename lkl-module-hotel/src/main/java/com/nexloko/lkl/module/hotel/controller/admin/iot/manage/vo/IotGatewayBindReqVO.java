package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/** 网关批量绑定/解绑子设备。一次请求天然支持一对一和一对多。 */
@Data
public class IotGatewayBindReqVO {
    @NotEmpty(message = "子设备不能为空")
    private List<Long> subIds;

    @NotNull(message = "网关不能为空")
    private Long gatewayId;

    /**
     * 绑定时是否同步下发设备侧配置。
     *
     * <p>未传时按 true 处理；当前仅已确认的 BLE 直连门锁会自动下发 F0/04，
     * 其它逻辑子设备只建立平台拓扑，不擅自拼接未知协议。</p>
     */
    private Boolean sendConfigCommand;

    /**
     * 解绑 BLE_DIRECT 门锁时，是否明确允许“仅解除平台关系”。
     *
     * <p>正常 BLE_DIRECT 解绑按项目/固件新增约定下发：F0/04 + 原 slot + FFFFFFFFFFFF，
     * 并等待 C5/02 成功后再删除平台关系。该字段仅用于故障运维逃生：显式 true 时不发设备命令，
     * 只解除平台关系；调用者必须自行确认设备侧槽位已经清理。</p>
     */
    private Boolean forcePlatformOnly;
}
