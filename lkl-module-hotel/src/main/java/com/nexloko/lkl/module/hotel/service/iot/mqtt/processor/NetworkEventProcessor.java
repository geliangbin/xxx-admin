package com.nexloko.lkl.module.hotel.service.iot.mqtt.processor;

import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventLogService;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventProcessor;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceStatusMapper;
import com.nexloko.lkl.module.hotel.service.selfiot.impl.SelfIotOtaManager;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/**
 * 网络/网关状态事件处理器。
 * C1/01 中的 wifiFirmwareVersionHex 可在网关 OTA 重启后立即确认目标版本，无需定时扫描。
 */
@Component
public class NetworkEventProcessor implements UplinkEventProcessor {

    @Resource private UplinkEventLogService eventLogService;
    @Resource private SelfIotOtaManager otaManager;
    @Resource private SelfIotDeviceStatusMapper statusMapper;

    @Override
    public boolean support(UplinkEventContext context) {
        return context != null && "NETWORK".equals(context.getCategory());
    }

    @Override
    public void process(UplinkEventContext context) {
        eventLogService.write(context);
        if (context == null || context.getLogType() == null || context.getLogSubType() == null) return;
        if ((context.getLogType() & 0xFF) != 0xC1 || (context.getLogSubType() & 0xFF) != 0x01) return;
        if (context.getPayload() == null) return;
        Object wifiVersion = context.getPayload().get("wifiFirmwareVersionHex");
        Object bluetoothVersion = context.getPayload().get("meshFirmwareVersionHex");
        String wifiVersionText = wifiVersion == null ? null : String.valueOf(wifiVersion);
        String bluetoothVersionText = bluetoothVersion == null ? null : String.valueOf(bluetoothVersion);

        // C1/01 一次上报同时包含 WiFi MCU 与蓝牙/Mesh MCU 两套版本，分别持久化。
        statusMapper.updateGatewayFirmwareByMac(
                context.getGatewayMac(), wifiVersionText, bluetoothVersionText, context.getReportTime());

        // 既有 OTA 流程仍以 WiFi 固件为网关主固件版本，保持兼容。
        if (wifiVersionText != null) {
            otaManager.handleFirmwareReportedByMac(context.getGatewayMac(), wifiVersionText);
        }
    }
}
