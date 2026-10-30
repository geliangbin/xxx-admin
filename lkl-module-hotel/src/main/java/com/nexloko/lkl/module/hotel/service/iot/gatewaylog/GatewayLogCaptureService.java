package com.nexloko.lkl.module.hotel.service.iot.gatewaylog;

import com.nexloko.lkl.framework.iot.core.LklMqttMessage;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mongo.gatewaylog.GatewayLogRepository;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.LklGatewayDownlinkContentParser;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import javax.annotation.PostConstruct;
import java.util.concurrent.atomic.AtomicLong;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Non-transactional audit capture. All received/published bytes come from the transport boundary. */
@Slf4j
@Service
@RequiredArgsConstructor
public class GatewayLogCaptureService {
    private final GatewayLogRepository repository;
    private final Environment environment;
    private final AtomicLong appendSucceeded = new AtomicLong();
    private final AtomicLong appendFailed = new AtomicLong();
    private volatile Instant lastAppendAt;
    private volatile Instant lastFailureAt;
    @Value("${lkl.iot.gateway.audit.enabled:true}")
    private boolean enabled;
    private boolean disabledConfigOverridden;
    @Value("${lkl.iot.gateway.audit.environment:}")
    private String configuredEnvironment;

    public String environmentName() {
        String name = configuredEnvironment == null ? "" : configuredEnvironment.trim();
        if (name.isEmpty()) {
            name = Arrays.stream(environment.getActiveProfiles())
                    .filter(p -> p.equals("dev") || p.equals("test") || p.equals("prod"))
                    .findFirst().orElse("");
        }
        if (!name.equals("dev") && !name.equals("test") && !name.equals("prod")) {
            throw new IllegalStateException("Gateway audit environment must be explicitly dev/test/prod");
        }
        return name;
    }

    /**
     * The IoT gateway audit is mandatory in dev/test/prod. An external property source
     * may override YAML and accidentally set audit.enabled=false; never silently lose
     * telemetry. This changes only audit capture; MQTT business remains fail-open if
     * MongoDB insert fails (see save / GatewayLogRepository).
     */
    @PostConstruct
    public void logAuditConfiguration() {
        String activeEnvironment = environmentName();
        if (!enabled) {
            disabledConfigOverridden = true;
            enabled = true;
            log.warn("[gateway-audit][FORCED_ENABLED][environment={}] "
                    + "lkl.iot.gateway.audit.enabled=false was overridden; "
                    + "gateway audit is mandatory in dev/test/prod", activeEnvironment);
        }
        log.info("[gateway-audit][ENABLED][environment={},collection={}]",
                activeEnvironment, GatewayLogRepository.COLLECTION);
    }

    public Map<String, Object> diagnostic() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("enabled", enabled);
        status.put("configuredEnabled", !disabledConfigOverridden);
        status.put("configurationOverridden", disabledConfigOverridden);
        status.put("environment", environmentName());
        status.put("databaseCollection", GatewayLogRepository.COLLECTION);
        status.put("appendSucceededSinceStartup", appendSucceeded.get());
        status.put("appendFailedSinceStartup", appendFailed.get());
        status.put("lastAppendAt", lastAppendAt == null ? null : Date.from(lastAppendAt));
        status.put("lastFailureAt", lastFailureAt == null ? null : Date.from(lastFailureAt));
        return status;
    }

    private Document base(String direction, String kind) {
        Document doc = new Document();
        doc.put("schemaVersion", 1);
        doc.put("ingestId", UUID.randomUUID().toString());
        doc.put("environment", environmentName());
        doc.put("direction", direction);
        doc.put("logKind", kind);
        doc.put("createdAt", Date.from(Instant.now()));
        return doc;
    }

    private String save(Document doc) {
        if (!enabled) return null;
        if (!repository.append(doc)) {
            appendFailed.incrementAndGet();
            lastFailureAt = Instant.now();
            // Fail-open for MQTT business flow, but never claim an audit row was saved.
            return null;
        }
        appendSucceeded.incrementAndGet();
        lastAppendAt = Instant.now();
        return doc.getString("ingestId");
    }

    /** Capture the DEBUG simulator's publish boundary even when shared subscriptions
     *  deliver the payload to a different subscriber instance or environment. This
     *  attempt is distinct from a real consumer's UPLINK_FRAME, never an ACK. */
    public String simulatedUp(String topic, byte[] publishedBytes, LklGatewayMqttFrame frame,
                              int qos, boolean retained) {
        if (!enabled) return null;
        Document doc = base("UP", "SIMULATED_UPLINK");
        doc.put("sourceClient", "DEBUG_SIMULATOR");
        doc.put("sourceType", "DEBUG");
        doc.put("scopeType", "UNASSIGNED");
        doc.put("gatewayMac", frame.getGatewayMac());
        doc.put("topic", topic);
        doc.put("mqttQos", qos);
        doc.put("retain", retained);
        doc.put("frameKind", "PROTOCOL_51");
        doc.put("logType", frame.getCommandTypeHex());
        doc.put("logSubType", frame.getCommandSubTypeHex());
        doc.put("eventCode", frame.getCommandTypeHex() + "/" + frame.getCommandSubTypeHex());
        doc.put("logId", frame.getLogId());
        doc.put("logIdHex", frame.getLogIdHex());
        doc.put("rawPayloadHex", frame.getRawPayloadHex());
        doc.put("rawMqttPayloadHex", LklHexUtils.toHex(publishedBytes));
        doc.put("contentHex", frame.getContentHex());
        doc.put("rawByteLength", publishedBytes.length);
        doc.put("publishStatus", "PUBLISHING");
        doc.put("businessStatus", "NOT_APPLICABLE");
        doc.put("correlationStatus", "NOT_EXPECTED");
        doc.put("parseStatus", "OK");
        return save(doc);
    }

    public String down(SelfIotCommandDO command, String topic, byte[] payload,
                       LklGatewayMqttFrame frame, int qos) {
        if (!enabled) return null;
        Document doc = base("DOWN", "DOWNLINK_ATTEMPT");
        doc.put("sourceType", command.getSourceType());
        doc.put("commandNo", command.getCommandNo());
        doc.put("mysqlCommandId", command.getId());
        doc.put("operatorName", command.getCreator());
        doc.put("commandName", command.getCommandName());
        doc.put("businessAction", command.getAction());
        doc.put("ackMode", command.getAckMode());
        doc.put("storeId", command.getStoreId());
        doc.put("roomId", command.getRoomId());
        doc.put("scopeType", command.getStoreId() == null ? "UNASSIGNED" : "ASSIGNED");
        doc.put("deviceId", command.getDeviceId());
        doc.put("deviceMac", command.getDeviceMac());
        doc.put("gatewayMac", frame.getGatewayMac());
        doc.put("topic", topic);
        doc.put("mqttQos", qos);
        doc.put("retain", false);
        doc.put("frameKind", "PROTOCOL_50");
        doc.put("cmdType", frame.getCommandTypeHex());
        doc.put("cmdSubType", frame.getCommandSubTypeHex());
        doc.put("eventCode", frame.getCommandTypeHex() + "/" + frame.getCommandSubTypeHex());
        doc.put("protocolCommandId", frame.getCommandId());
        doc.put("commandIdHex", frame.getCommandIdHex());
        doc.put("rawPayloadHex", LklHexUtils.toHex(payload));
        doc.put("contentHex", frame.getContentHex());
        doc.put("rawByteLength", payload.length);
        doc.put("parseStatus", "OK");
        // Decode from the final published bytes. Do NOT use the sanitized operational log context.
        try {
            LklGatewayDownlinkContentParser.DecodedContent parsed =
                    LklGatewayDownlinkContentParser.parse(frame.getCommandType(), frame.getCommandSubType(), frame.getContent());
            doc.put("decoded", parsed.getFields());
            doc.put("warnings", parsed.getWarnings());
            if (doc.getString("commandName") == null) doc.put("commandName", parsed.getCommandName());
        } catch (RuntimeException parseError) {
            doc.put("parseStatus", "PARTIAL");
            doc.put("errors", java.util.Collections.singletonList(parseError.getClass().getSimpleName()));
        }
        doc.put("publishStatus", "PUBLISHING");
        doc.put("businessStatus", "PENDING");
        doc.put("publishStartedAt", Date.from(Instant.now()));
        return save(doc);
    }

    public void downResult(String ingestId, String status, String errorCode) {
        if (!enabled || ingestId == null) return;
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("publishStatus", status);
        values.put("publishedAt", Date.from(Instant.now()));
        values.put("publishErrorCode", errorCode);
        repository.patch(ingestId, values);
    }

    public String up(LklMqttMessage message, LklGatewayMqttFrame frame,
                     UplinkEventContext context, String packetId, int index, int count) {
        if (!enabled) return null;
        Document doc = base("UP", "UPLINK_FRAME");
        doc.put("sourceClient", "GATEWAY");
        doc.put("topic", message.getTopic());
        doc.put("productKey", message.getProductKey());
        doc.put("mqttIngressId", packetId);
        doc.put("frameIndex", index);
        doc.put("frameCount", count);
        doc.put("mqttQos", message.getQos());
        doc.put("retain", message.isRetained());
        doc.put("receivedAt", Date.from(message.getReceivedAt()));
        doc.put("rawMqttPayloadHex", message.getPayloadAsHex());
        // frame carries original bytes, unlike UplinkEventContext (which strips sensitive F0/09).
        doc.put("rawPayloadHex", frame.getRawPayloadHex());
        doc.put("rawByteLength", frame.getRawPayload().length);
        doc.put("contentHex", frame.getContentHex());
        doc.put("contentLength", frame.getContentLength());
        doc.put("frameKind", "PROTOCOL_51");
        doc.put("gatewayMac", frame.getGatewayMac());
        doc.put("topicGatewayMac", message.getDeviceMac());
        doc.put("topicGatewayMacMatched", context.getTopicGatewayMacMatched());
        doc.put("identityVerified", context.getTopicGatewayMacMatched());
        doc.put("scopeType", "UNASSIGNED");
        doc.put("logType", frame.getCommandTypeHex());
        doc.put("logSubType", frame.getCommandSubTypeHex());
        doc.put("eventCode", frame.getCommandTypeHex() + "/" + frame.getCommandSubTypeHex());
        doc.put("logId", frame.getLogId());
        doc.put("logIdHex", frame.getLogIdHex());
        doc.put("wireSeconds", frame.getUtcSeconds());
        doc.put("eventName", context.getEventName());
        doc.put("decoded", context.getPayload());
        doc.put("warnings", context.getWarnings());
        doc.put("parseStatus", "OK");
        doc.put("processingStatus", "RECEIVED");
        doc.put("correlationStatus", "UNMATCHED");
        doc.put("sessionEpoch", context.getMqttSessionEpoch());
        if (context.getUtcSeconds() != null && context.getUtcSeconds() > 0) {
            doc.put("reportedAt", Date.from(Instant.ofEpochSecond(context.getUtcSeconds())));
        }
        return save(doc);
    }

    public void upResult(String ingestId, UplinkEventContext context, Long eventId,
                         Long storeId, Long roomId, String deviceMac, Long deviceId,
                         String deviceName, Long bindId, Integer deviceType, String status) {
        if (!enabled || ingestId == null) return;
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("processingStatus", status);
        values.put("processedAt", Date.from(Instant.now()));
        values.put("storeId", storeId);
        values.put("roomId", roomId);
        values.put("scopeType", storeId == null ? "UNASSIGNED" : "ASSIGNED");
        values.put("mysqlEventId", eventId);
        values.put("deviceMac", deviceMac == null ? context.getGatewayMac() : deviceMac);
        values.put("deviceId", deviceId);
        values.put("deviceName", deviceName);
        values.put("bindId", bindId);
        values.put("deviceType", deviceType);
        values.put("sessionEpoch", context.getMqttSessionEpoch());
        values.put("matchedCommandNo", context.getMatchedCommandNo());
        values.put("commandAckMatched", Boolean.TRUE.equals(context.getCommandAckMatched()));
        values.put("correlationStatus", Boolean.TRUE.equals(context.getCommandAckMatched()) ? "MATCHED" : "UNMATCHED");
        repository.patch(ingestId, values);
        // Heartbeat ACK may have been published before this MySQL transaction committed.
        // Fill its original-store snapshot without changing the business acknowledgment flow.
        if (storeId != null && Integer.valueOf(0xC1).equals(context.getLogType())
                && Integer.valueOf(0x01).equals(context.getLogSubType())) {
            repository.assignRelatedAck(ingestId, storeId, roomId);
        }
    }

    public void upFailure(String ingestId, RuntimeException error) {
        if (!enabled || ingestId == null) return;
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("processingStatus", "FAILED");
        values.put("errorStage", "BUSINESS_DISPATCH");
        values.put("errors", java.util.Collections.singletonList(error.getClass().getSimpleName()));
        repository.patch(ingestId, values);
    }

    public void invalidUp(LklMqttMessage message, RuntimeException error) {
        if (!enabled) return;
        Document doc = base("UP", "INVALID_UPLINK");
        doc.put("topic", message.getTopic());
        doc.put("gatewayMac", message.getDeviceMac());
        doc.put("rawMqttPayloadHex", message.getPayloadAsHex());
        doc.put("rawPayloadHex", message.getPayloadAsHex());
        doc.put("rawByteLength", message.getPayloadLength());
        doc.put("mqttQos", message.getQos());
        doc.put("retain", message.isRetained());
        doc.put("receivedAt", Date.from(message.getReceivedAt()));
        doc.put("scopeType", "UNASSIGNED");
        doc.put("errorStage", "FRAME_DECODE");
        doc.put("parseStatus", "INVALID_FRAME");
        doc.put("processingStatus", "FAILED");
        doc.put("errors", java.util.Collections.singletonList(error.getClass().getSimpleName()));
        save(doc);
    }

    public String heartbeatAck(UplinkEventContext context, String topic, String payload, int qos) {
        if (!enabled) return null;
        Document doc = base("DOWN", "HEARTBEAT_ACK");
        doc.put("sourceClient", "SYSTEM");
        doc.put("gatewayMac", context.getGatewayMac());
        doc.put("deviceMac", context.getGatewayMac());
        doc.put("productKey", context.getProductKey());
        doc.put("topic", topic);
        doc.put("mqttQos", qos);
        doc.put("retain", false);
        doc.put("relatedIngestId", context.getAuditIngestId());
        doc.put("logIdHex", context.getLogIdHex());
        doc.put("sessionEpoch", context.getMqttSessionEpoch());
        doc.put("frameKind", "ASCII_HEARTBEAT_ACK");
        doc.put("contentText", payload);
        doc.put("rawPayloadHex", LklHexUtils.toHex(payload.getBytes(StandardCharsets.UTF_8)));
        doc.put("parseStatus", "NOT_APPLICABLE");
        doc.put("publishStatus", "PUBLISHING");
        Document related = repository.related(context.getAuditIngestId());
        if (related != null) {
            doc.put("storeId", related.get("storeId"));
            doc.put("roomId", related.get("roomId"));
        }
        doc.put("scopeType", doc.get("storeId") == null ? "UNASSIGNED" : "ASSIGNED");
        return save(doc);
    }
}
