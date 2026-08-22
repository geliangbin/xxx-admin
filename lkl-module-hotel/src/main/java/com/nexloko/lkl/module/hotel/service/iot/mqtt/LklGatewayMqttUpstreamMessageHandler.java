package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import com.nexloko.lkl.framework.iot.core.LklMqttMessage;
import com.nexloko.lkl.framework.iot.core.LklMqttMessageHandler;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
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
                    message.getTopic(), receivedPayload.length, protocolPayload.length, frame.getRawPayloadHex());
        }
        dispatcher.dispatch(context);
    }
}
