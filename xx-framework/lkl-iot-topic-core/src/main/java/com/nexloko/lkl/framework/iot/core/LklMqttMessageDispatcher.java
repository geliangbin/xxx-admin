package com.nexloko.lkl.framework.iot.core;

import com.nexloko.lkl.framework.iot.core.util.LklMqttPayloadLogSanitizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.List;

/**
 * MQTT 消息分发器。
 */
public class LklMqttMessageDispatcher {

    private static final Logger log = LoggerFactory.getLogger(LklMqttMessageDispatcher.class);

    private final List<LklMqttMessageHandler> handlers;

    public LklMqttMessageDispatcher(List<LklMqttMessageHandler> handlers) {
        this.handlers = handlers == null ? Collections.emptyList() : handlers;
    }

    public void dispatch(LklMqttMessage message) {
        if (message == null) {
            return;
        }
        boolean matched = false;
        for (LklMqttMessageHandler handler : handlers) {
            try {
                if (handler.supports(message)) {
                    matched = true;
                    handler.handle(message);
                }
            } catch (Exception ex) {
                log.error("【MQTT消息处理异常】topic={}, payloadHex={}, payloadBytes={}",
                        message.getTopic(), LklMqttPayloadLogSanitizer.safeHex(message.getPayload(), 256), message.getPayloadLength(), ex);
            }
        }
        if (!matched) {
            log.debug("【MQTT消息未匹配处理器】topic={}, payloadHex={}, payloadBytes={}",
                    message.getTopic(), LklMqttPayloadLogSanitizer.safeHex(message.getPayload(), 256), message.getPayloadLength());
        }
    }
}
