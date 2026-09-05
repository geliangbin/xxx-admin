package com.nexloko.lkl.module.hotel.service.iot.mqtt.processor;

import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventLogService;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventProcessor;
import com.nexloko.lkl.module.hotel.service.selfiot.impl.SelfIotOtaManager;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/**
 * OTA 上行事件处理器。
 *
 * <p>OTA 回执不新增独立 MQTT Topic，直接复用既有 thing/event。
 * C2/04~07 是当前工程/固件已有扩展约定；用户本次提供的单页协议 PDF 未列出这些上行码，
 * 因此不能把它当作 PDF 已确认内容。</p>
 */
@Component
public class OtaEventProcessor implements UplinkEventProcessor {

    @Resource private UplinkEventLogService eventLogService;
    @Resource private SelfIotOtaManager otaManager;

    @Override
    public boolean support(UplinkEventContext context) {
        return context != null && "OTA".equals(context.getCategory());
    }

    @Override
    public void process(UplinkEventContext context) {
        // 先落库并完成 gatewayMac + logId + F1/09 <-> 当前固件C2/04~07扩展回执的严格 ACK 匹配。
        eventLogService.write(context);
        // eventLogService 会把 matchedCommandNo 回填到 context，再收敛 OTA task 状态。
        otaManager.handleUplinkProgress(context);
    }
}
