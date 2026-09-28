package com.nexloko.lkl.module.hotel.service.iot.mqtt.processor;

import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventLogService;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventProcessor;
import com.nexloko.lkl.module.hotel.service.iot.status.GatewayHeartbeatService;
import com.nexloko.lkl.module.hotel.service.selfiot.impl.SelfIotFirmwareVersionReportService;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/**
 * 网络/网关状态事件处理器。
 * C1/01 中的 wifiFirmwareVersionHex 可在网关 OTA 重启后立即确认目标版本，无需定时扫描。
 */
@Component
public class NetworkEventProcessor implements UplinkEventProcessor {

    @Resource private UplinkEventLogService eventLogService;
    @Resource private SelfIotFirmwareVersionReportService firmwareVersionReportService;
    @Resource private GatewayHeartbeatService gatewayHeartbeatService;

    @Override
    public boolean support(UplinkEventContext context) {
        return context != null && "NETWORK".equals(context.getCategory());
    }

    @Override
    public void process(UplinkEventContext context) {
        eventLogService.write(context);
        if (context == null || context.getLogType() == null || context.getLogSubType() == null) return;
        if ((context.getLogType() & 0xFF) != 0xC1 || (context.getLogSubType() & 0xFF) != 0x01) return;

        // C1/01 同时承担“网关业务状态 + 应用层在线心跳”。
        // 先提交心跳状态，再发布固定 ACK；ACK 失败会抛异常，由上层短重试再次发布，
        // 而事件表/心跳状态均为幂等更新，不会因为 QoS1 或重试产生错误状态。
        boolean validHeartbeat = gatewayHeartbeatService.recordHeartbeat(context);
        if (validHeartbeat) {
            gatewayHeartbeatService.publishAck(context);
        }

        if (context.getPayload() == null) return;
        Object wifiVersion = context.getPayload().get("wifiFirmwareVersionHex");
        Object bluetoothVersion = context.getPayload().get("meshFirmwareVersionHex");
        String wifiVersionText = wifiVersion == null ? null : String.valueOf(wifiVersion);
        String bluetoothVersionText = bluetoothVersion == null ? null : String.valueOf(bluetoothVersion);

        // C1/01 是设备真实版本上报：同时更新 h_device.firmware_version 与
        // h_self_iot_device_status 的主版本/WiFi版本/蓝牙版本，不依赖 OTA 任务表。
        firmwareVersionReportService.updateGatewaySnapshotByMac(
                context.getGatewayMac(), wifiVersionText, bluetoothVersionText, context.getReportTime());
    }
}
