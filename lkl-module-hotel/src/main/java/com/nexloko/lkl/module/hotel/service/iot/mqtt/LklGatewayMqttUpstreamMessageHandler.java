package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import com.nexloko.lkl.framework.iot.core.LklMqttMessage;
import com.nexloko.lkl.framework.iot.core.LklMqttMessageHandler;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklMqttPayloadLogSanitizer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.Arrays;

@Slf4j
@Component
public class LklGatewayMqttUpstreamMessageHandler
        implements LklMqttMessageHandler {

    @Resource
    private UplinkEventDispatcher dispatcher;

    @Resource
    private UplinkEventCategoryResolver categoryResolver;


    @Override
    public boolean supports(LklMqttMessage message) {
        return message != null
                && message.getTopicInfo() != null
                && message.getTopicInfo().isEvent();
    }


    @Override
    public void handle(LklMqttMessage message) {
        byte[] receivedPayload = message.getPayload();
        byte[] protocolPayload = LklGatewayMqttFrameCodec.normalizeUplinkPayload(receivedPayload);
        boolean asciiHexCompatibility = !Arrays.equals(receivedPayload, protocolPayload);

        LklGatewayMqttFrame frame = LklGatewayMqttFrameCodec.parseUplinkPayload(receivedPayload);
        UplinkEventContext context = UplinkEventContext.from(message, frame, categoryResolver);
        if (asciiHexCompatibility) {
            context.getWarnings().add("MQTT payload以ASCII HEX文本发送，后台已兼容解码；正式设备和mqtt.fx应发送原始二进制");
            log.warn("[LKL网关MQTT上行][ASCII HEX兼容解码] topic={}, receivedBytes={}, protocolBytes={}, protocolPayloadHex={}",
                    message.getTopic(), receivedPayload.length, protocolPayload.length, LklMqttPayloadLogSanitizer.safeHex(protocolPayload, 120));
        }
        dispatchWithTransientRetry(context);
    }

    /**
     * QoS1 只保证 MQTT 传输层至少一次，不保证业务数据库一定成功。
     * 这里提供轻量、进程内的短重试；事件表幂等键会拦截已成功落库后的重复执行。
     * 不引入 Kafka，也不进行无限重试。
     */
    private void dispatchWithTransientRetry(UplinkEventContext context) {
        RuntimeException last = null;
        final long[] backoffMillis = {0L, 100L, 300L};
        for (int attempt = 1; attempt <= backoffMillis.length; attempt++) {
            if (backoffMillis[attempt - 1] > 0) {
                try {
                    Thread.sleep(backoffMillis[attempt - 1]);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("MQTT上行业务重试被中断", ex);
                }
            }
            try {
                dispatcher.dispatch(context);
                return;
            } catch (RuntimeException ex) {
                last = ex;
                log.warn("[LKL网关MQTT上行][业务处理失败][attempt={}/{}] gatewayMac={}, logId={}, type={}/{}, error={}",
                        attempt, backoffMillis.length, context.getGatewayMac(), context.getLogId(),
                        String.format("%02X", context.getLogType()), String.format("%02X", context.getLogSubType()),
                        ex.getMessage());
            }
        }
        throw last == null ? new IllegalStateException("MQTT上行业务处理失败") : last;
    }
}
