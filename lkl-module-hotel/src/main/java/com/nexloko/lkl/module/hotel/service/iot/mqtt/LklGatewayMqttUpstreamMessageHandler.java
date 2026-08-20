package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.iot.core.LklMqttMessage;
import com.nexloko.lkl.framework.iot.core.LklMqttMessageHandler;
import com.nexloko.lkl.framework.iot.core.LklMqttTopicInfo;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.SelfIotEventReportReqDTO;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotGatewayService;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotGatewayTopologyService;
import com.nexloko.lkl.module.hotel.service.selfiot.protocol.LklGatewayBleProtocol;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * LKL 网关 MQTT 上行消息处理器。
 *
 * <p>消费 Topic：sys/{productKey}/{gatewayMac}/thing/event。</p>
 * <p>后台默认订阅：$share/group/sys/+/+/thing/event。</p>
 * <p>Payload 必须是真实 byte[]，不能是 ASCII HEX 字符串。</p>
 */
@Slf4j
@Component
public class LklGatewayMqttUpstreamMessageHandler implements LklMqttMessageHandler {

    @Resource
    private SelfIotGatewayService selfIotGatewayService;

    @Resource
    private SelfIotGatewayTopologyService topologyService;

    @Override
    public boolean supports(LklMqttMessage message) {
        if (message == null) {
            return false;
        }
        LklMqttTopicInfo topicInfo = message.getTopicInfo();
        return topicInfo != null && topicInfo.isEvent();
    }

    @Override
    public void handle(LklMqttMessage message) {
        byte[] payload = message.getPayload();
        if (!LklGatewayMqttFrameCodec.isLikelyGatewayFrame(payload)) {
            log.warn("[LKL网关MQTT上行][跳过][payload不是网关二进制帧] topic={}, payloadBytes={}, payloadHex={}, payloadTextPreview={}",
                    message.getTopic(), message.getPayloadLength(), LklHexUtils.abbreviateHex(payload, 120), safeText(payload));
            return;
        }

        LklGatewayMqttFrame frame = LklGatewayMqttFrameCodec.parseUplink(payload);
        LklMqttTopicInfo topicInfo = message.getTopicInfo();
        String topicGatewayMac = topicInfo == null ? null : topicInfo.getDeviceMac();
        if (topicGatewayMac != null && !Objects.equals(topicGatewayMac, frame.getGatewayMac())) {
            log.warn("[LKL网关MQTT上行][Topic网关MAC与Payload网关MAC不一致] topic={}, topicGatewayMac={}, payloadGatewayMac={}, payloadHex={}",
                    message.getTopic(), topicGatewayMac, frame.getGatewayMac(), frame.getRawPayloadHex());
        }

        Map<String, Object> payloadMap = new LinkedHashMap<>();
        payloadMap.put("topic", message.getTopic());
        payloadMap.put("productKey", topicInfo == null ? null : topicInfo.getProductKey());
        payloadMap.put("gatewayMac", frame.getGatewayMac());
        payloadMap.put("frameHead", frame.getFrameHeadHex());
        payloadMap.put("utcSeconds", frame.getUtcSeconds());
        payloadMap.put("utcTime", frame.getUtcInstant() == null ? null : frame.getUtcInstant().toString());
        payloadMap.put("logId", frame.getLogId());
        payloadMap.put("logIdHex", frame.getLogIdHex());
        payloadMap.put("logType", frame.getCommandTypeHex());
        payloadMap.put("logSubType", frame.getCommandSubTypeHex());
        payloadMap.put("contentLength", frame.getContentLength());
        payloadMap.put("contentHex", frame.getContentHex());
        payloadMap.put("rawPayloadHex", frame.getRawPayloadHex());
        payloadMap.put("mqttQos", message.getQos());
        payloadMap.put("mqttRetained", message.isRetained());
        payloadMap.put("protocolVersion", message.getProtocolVersion() == null ? null : message.getProtocolVersion().name());
        payloadMap.put("receivedAt", message.getReceivedAt() == null ? null : message.getReceivedAt().toString());

        LocalDateTime reportTime = resolveReportTime(frame);
        enrichAndRouteProtocolEvent(frame, payloadMap, reportTime);

        SelfIotEventReportReqDTO reqDTO = new SelfIotEventReportReqDTO();
        reqDTO.setGatewayMac(frame.getGatewayMac());
        reqDTO.setDeviceMac(frame.getGatewayMac());
        reqDTO.setEventName("MQTT上行日志-" + frame.getCommandTypeHex() + frame.getCommandSubTypeHex());
        reqDTO.setReportTime(reportTime);
        reqDTO.setPayload(payloadMap);

        selfIotGatewayService.reportEvent(reqDTO);

        log.info("[LKL网关MQTT上行][完成] topic={}, productKey={}, gatewayMac={}, logType={}, logSubType={}, logId={}, payloadBytes={}, contentHex={}",
                message.getTopic(), topicInfo == null ? null : topicInfo.getProductKey(), frame.getGatewayMac(),
                frame.getCommandTypeHex(), frame.getCommandSubTypeHex(), frame.getLogIdHex(),
                message.getPayloadLength(), frame.getContentHex());
        log.debug("[LKL网关MQTT上行][入库payload] {}", JsonUtils.toJsonString(payloadMap));
    }


    private void enrichAndRouteProtocolEvent(LklGatewayMqttFrame frame, Map<String, Object> payloadMap, LocalDateTime reportTime) {
        int logType = frame.getCommandType();
        int logSubType = frame.getCommandSubType();
        byte[] content = frame.getContent();

        if (logType == LklGatewayBleProtocol.LOG_TYPE_GATEWAY_EVENT
                && logSubType == LklGatewayBleProtocol.LOG_SUB_TYPE_GATEWAY_SNAPSHOT) {
            Map<String, Object> snapshot = LklGatewayBleProtocol.parseGatewaySnapshot(content);
            payloadMap.putAll(snapshot);
            topologyService.reportGatewaySnapshot(frame.getGatewayMac(), payloadMap, reportTime);
            return;
        }

        LklGatewayBleProtocol.ParsedChildContent child = LklGatewayBleProtocol.parseChildContent(content);
        if (child == null || child.getChildMac() == null) {
            return;
        }
        payloadMap.put("childMac", child.getChildMac());
        payloadMap.put("childProtocol", child.getProtocol());
        payloadMap.put("childFound", child.getFound());
        payloadMap.put("childSignalStrength", child.getSignalStrength());
        payloadMap.put("childBroadcastHex", child.getBroadcastHex());

        if (logType == LklGatewayBleProtocol.LOG_TYPE_BLE_PASSTHROUGH
                && logSubType == LklGatewayBleProtocol.LOG_SUB_TYPE_LOCK_LOG) {
            topologyService.reportChildRuntimeStatus(frame.getGatewayMac(), child.getChildMac(), null, 1, 1,
                    child.getSignalStrength(), child.getBroadcastHex(), "lock_log", "BLE透传门锁日志", payloadMap, reportTime);
            return;
        }

        if (logType == LklGatewayBleProtocol.LOG_TYPE_BLE_DIRECT
                && (logSubType == LklGatewayBleProtocol.LOG_SUB_TYPE_DIRECT_CONNECTED
                || logSubType == LklGatewayBleProtocol.LOG_SUB_TYPE_DIRECT_DISCONNECTED)) {
            int online = logSubType == LklGatewayBleProtocol.LOG_SUB_TYPE_DIRECT_CONNECTED ? 1 : 0;
            topologyService.reportChildRuntimeStatus(frame.getGatewayMac(), child.getChildMac(), null, online, online,
                    child.getSignalStrength(), child.getBroadcastHex(),
                    online == 1 ? "ble_direct_connected" : "ble_direct_disconnected",
                    online == 1 ? "BLE直连门锁连接成功" : "BLE直连门锁断开连接",
                    payloadMap, reportTime);
            return;
        }

        if ("F00401+MAC".equals(child.getProtocol())) {
            Integer online = Boolean.FALSE.equals(child.getFound()) ? 0 : 1;
            topologyService.reportChildRuntimeStatus(frame.getGatewayMac(), child.getChildMac(), null, online, null,
                    child.getSignalStrength(), child.getBroadcastHex(), "child_broadcast",
                    Boolean.FALSE.equals(child.getFound()) ? "未搜索到配置门锁广播" : "搜索到配置门锁广播",
                    payloadMap, reportTime);
        }
    }
    private LocalDateTime resolveReportTime(LklGatewayMqttFrame frame) {
        Instant instant = frame.getUtcInstant();
        if (instant == null || instant.getEpochSecond() <= 0) {
            return LocalDateTime.now();
        }
        return LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
    }

    private String safeText(byte[] payload) {
        if (payload == null || payload.length == 0) {
            return "";
        }
        String text = new String(payload, StandardCharsets.UTF_8).replaceAll("[\\r\\n\\t]", " ");
        return text.length() > 80 ? text.substring(0, 80) + "..." : text;
    }
}
