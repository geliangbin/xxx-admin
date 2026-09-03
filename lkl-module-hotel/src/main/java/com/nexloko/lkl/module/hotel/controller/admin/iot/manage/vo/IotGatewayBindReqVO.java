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
     * <p>现有协议资料没有定义 F004 的删除/解绑字节，因此后台不能发明 F00400。
     * 对 BLE_DIRECT 关系，调用方必须显式置 true 才允许平台侧解绑。</p>
     */
    private Boolean forcePlatformOnly;
}
