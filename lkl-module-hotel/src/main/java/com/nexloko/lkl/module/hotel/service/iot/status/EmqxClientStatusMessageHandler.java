package com.nexloko.lkl.module.hotel.service.iot.status;

import com.fasterxml.jackson.databind.ObjectMapper;

import com.nexloko.lkl.framework.iot.core.LklMqttMessage;
import com.nexloko.lkl.framework.iot.core.LklMqttMessageHandler;
import com.nexloko.lkl.framework.iot.core.LklMqttTopicMatcher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * lkl-server 订阅 sys/lkl-platform/emqx/client/+ 后的统一入口。
 *
 * <p>职责边界：本类只负责 MQTT Topic 匹配、JSON 解析和分派；
 * 是否属于真实设备、如何入库、如何防乱序，由 EmqxClientStatusService 完成。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmqxClientStatusMessageHandler implements LklMqttMessageHandler {

    private final ObjectMapper objectMapper;
    private final EmqxClientStatusService emqxClientStatusService;

    @Override
    public boolean supports(LklMqttMessage message) {
        return message != null
                && LklMqttTopicMatcher.match(EmqxClientStatusTopics.CLIENT_STATUS, message.getTopic());
    }

    @Override
    public void handle(LklMqttMessage message) {
        if (message == null || message.getPayload() == null) {
            log.warn("[EMQX客户端状态事件][忽略] message或payload为空");
            return;
        }

        String topic = message.getTopic();
        EmqxClientEventType eventType = resolveEventType(topic);
        if (eventType == null) {
            log.debug("[EMQX客户端状态事件][忽略] 非状态Topic topic={}", topic);
            return;
        }

        String json = new String(message.getPayload(), StandardCharsets.UTF_8);
        if (json.trim().isEmpty()) {
            log.warn("[EMQX客户端状态事件][忽略] payload为空。请检查 EMQX Republish Action 的 Payload，不能留空，topic={}", topic);
            return;
        }
        if ("${.}".equals(json.trim())) {
            log.warn("[EMQX客户端状态事件][忽略] payload仍是未渲染模板 ${.}。请把 Republish Payload 改为显式 JSON 模板，topic={}", topic);
            return;
        }

        log.info("[EMQX客户端状态事件][原始消息] topic={}, payloadBytes={}, payload={}",
                topic, message.getPayloadLength(), abbreviate(json, 1000));

        try {
            EmqxClientStatusEvent event = objectMapper.readValue(json, EmqxClientStatusEvent.class);
            if (event.getClientid() == null || event.getClientid().trim().isEmpty()) {
                log.warn("[EMQX客户端状态事件][忽略] clientid为空 topic={}, payload={}", topic, json);
                return;
            }

            log.info("[EMQX客户端状态事件][接收] type={}, clientId={}, username={}, reason={}, node={}, topic={}",
                    eventType, event.getClientid(), event.getUsername(), event.getReason(), event.getNode(), topic);

            if (eventType == EmqxClientEventType.CONNECTED) {
                emqxClientStatusService.handleConnected(event);
            } else {
                emqxClientStatusService.handleDisconnected(event);
            }
        } catch (Exception ex) {
            log.error("[EMQX客户端状态事件][处理失败] topic={}, payload={}", topic, json, ex);
        }
    }

    private String abbreviate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength) + "...";
    }

    private EmqxClientEventType resolveEventType(String topic) {
        if (EmqxClientStatusTopics.isConnectedTopic(topic)) {
            return EmqxClientEventType.CONNECTED;
        }
        if (EmqxClientStatusTopics.isDisconnectedTopic(topic)) {
            return EmqxClientEventType.DISCONNECTED;
        }
        return null;
    }
}
