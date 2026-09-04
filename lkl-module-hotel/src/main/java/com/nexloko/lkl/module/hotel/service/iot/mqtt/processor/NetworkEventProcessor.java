package com.nexloko.lkl.module.hotel.service.iot.mqtt.processor;

import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventLogService;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventProcessor;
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
        Object version = context.getPayload().get("wifiFirmwareVersionHex");
        if (version != null) {
            otaManager.handleFirmwareReportedByMac(context.getGatewayMac(), String.valueOf(version));
        }
    }
}
