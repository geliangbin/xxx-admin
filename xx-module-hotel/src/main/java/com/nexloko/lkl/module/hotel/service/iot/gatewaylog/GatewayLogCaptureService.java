package com.nexloko.lkl.module.hotel.service.iot.gatewaylog;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.exception.HotelExceptionSupport.exceptionWithCause;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import com.nexloko.lkl.framework.iot.core.LklMqttMessage;
import com.nexloko.lkl.framework.iot.core.GatewayMqttPublishAuditRecorder;
import com.nexloko.lkl.framework.iot.core.LklMqttTopicParser;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.mongo.gatewaylog.GatewayLogRepository;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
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
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;

/** Non-transactional audit capture. All received/published bytes come from the transport boundary. */
@Slf4j
@Service
@RequiredArgsConstructor
public class GatewayLogCaptureService implements GatewayMqttPublishAuditRecorder {
    private final GatewayLogRepository repository;
    private final Environment environment;
    private final AtomicLong appendSucceeded = new AtomicLong();
    private final AtomicLong appendFailed = new AtomicLong();
    private volatile Instant lastAppendAt;
    private volatile Instant lastFailureAt;

    private RoomDeviceBindMapper roomDeviceBindMapper;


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
            throw exception(HOTEL_GATEWAY_LOG_CAPTURE_214);
        }
        return name;
    }

    /**
     * The IoT gateway audit is mandatory in dev/test/prod. An external property source
     * may override YAML and accidentally set audit.enabled=false; never silently lose
     * telemetry. A command is not published when its mandatory Mongo audit insert fails.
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
            // Fail closed: never allow a gateway command/simulation to leave the server
            // without its Mongo audit row. Uplink business processing is also held until
            // its raw ingress fact has been persisted.
            throw exception(HOTEL_GATEWAY_LOG_CAPTURE_215);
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
        return simulatedUp(topic, publishedBytes, frame, qos, retained, "OBSERVE_ONLY");
    }

    public String simulatedUp(String topic, byte[] publishedBytes, LklGatewayMqttFrame frame,
                              int qos, boolean retained, String simulationMode) {
        if (!enabled) return null;
        Document doc = base("UP", "SIMULATED_UPLINK");
        Map<String, Object> caller = GatewayAuditContextResolver.resolve("PC_DEBUG");
        doc.putAll(caller);
        doc.put("sourceClient", "DEBUG_SIMULATOR");
        doc.put("sourceType", "DEBUG");
        doc.put("sourceChannel", "PC_DEBUG");
        doc.put("scopeType", "UNASSIGNED");
        doc.put("gatewayMac", frame.getGatewayMac());
        doc.put("topic", topic);
        try { doc.put("productKey", LklMqttTopicParser.parse(topic).getProductKey()); } catch (RuntimeException ignored) { }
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
        doc.put("payloadSha256", sha256(publishedBytes));
        doc.put("simulation", true);
        doc.put("simulationMode", normalizeSimulationMode(simulationMode));
        doc.put("simulationIngestId", doc.getString("ingestId"));
        doc.put("simulationMatched", false);
        applyGatewayScope(doc, frame.getGatewayMac());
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
        doc.putAll(GatewayAuditContextResolver.resolve(null));
        doc.put("sourceType", command.getSourceType());
        doc.put("commandNo", command.getCommandNo());
        Map<String, Object> commandPayload = parseJsonMap(command.getPayloadJson());
        copyBusinessMetadata(doc, commandPayload);
        Object auditValue = commandPayload.get("_audit");
        if (auditValue instanceof Map) {
            doc.putAll((Map<String, Object>) auditValue);
        } else {
            Document accepted = repository.findCommandRequest(environmentName(), command.getCommandNo());
            if (accepted != null) {
                for (String key : Arrays.asList("sourceChannel", "sourceClient", "operatorId", "operatorName",
                        "anonymousAccess", "authMode", "externalAppId", "requestId", "requestUri", "clientIp",
                        "storeId", "roomId", "deviceId", "bindId")) {
                    if (accepted.containsKey(key)) doc.put(key, accepted.get(key));
                }
            }
        }
        doc.put("sourceChannel", firstNonBlank(doc.getString("sourceChannel"), "INTERNAL"));
        doc.put("sourceClient", doc.getString("sourceChannel"));
        doc.put("mysqlCommandId", command.getId());
        doc.put("operatorName", firstNonBlank(doc.getString("operatorName"), command.getCreator()));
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
        try { doc.put("productKey", LklMqttTopicParser.parse(topic).getProductKey()); } catch (RuntimeException ignored) { }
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
                    LklGatewayDownlinkContentParser.parseForAudit(frame.getCommandType(), frame.getCommandSubType(), frame.getContent());
            doc.put("decoded", parsed.getFields());
            doc.put("warnings", parsed.getWarnings());
            if (doc.getString("commandName") == null) doc.put("commandName", parsed.getCommandName());
        } catch (RuntimeException parseError) {
            doc.put("parseStatus", "PARTIAL");
            doc.put("errors", Collections.singletonList(parseError.getClass().getSimpleName()));
        }
        doc.put("publishStatus", "PUBLISHING");
        doc.put("businessStatus", "PENDING");
        doc.put("publishStartedAt", Date.from(Instant.now()));
        return save(doc);
    }

    /** Persist the accepted command intent before the asynchronous delivery attempt. */
    public String commandRequested(SelfIotCommandDO command) {
        if (!enabled || command == null) return null;
        if (repository.existsCommandRequest(environmentName(), command.getCommandNo())) return null;
        Document doc = base("DOWN", "COMMAND_REQUEST");
        doc.putAll(GatewayAuditContextResolver.resolve(null));
        Map<String, Object> payload = parseJsonMap(command.getPayloadJson());
        copyBusinessMetadata(doc, payload);
        Object auditValue = payload.get("_audit");
        if (auditValue instanceof Map) doc.putAll((Map<String, Object>) auditValue);
        doc.put("sourceType", command.getSourceType());
        doc.put("sourceChannel", firstNonBlank(doc.getString("sourceChannel"), "INTERNAL"));
        doc.put("sourceClient", doc.getString("sourceChannel"));
        doc.put("operatorName", firstNonBlank(doc.getString("operatorName"), command.getCreator()));
        doc.put("commandNo", command.getCommandNo());
        doc.put("mysqlCommandId", command.getId());
        doc.put("commandName", command.getCommandName());
        doc.put("businessAction", command.getAction());
        doc.put("ackMode", command.getAckMode());
        doc.put("storeId", command.getStoreId());
        doc.put("roomId", command.getRoomId());
        doc.put("scopeType", command.getStoreId() == null ? "UNASSIGNED" : "ASSIGNED");
        doc.put("deviceId", command.getDeviceId());
        doc.put("deviceMac", command.getDeviceMac());
        doc.put("gatewayMac", command.getGatewayMac());
        doc.put("payloadJson", command.getPayloadJson());
        doc.put("commandType", command.getCommandType());
        if (payload.get("cmdType") != null) doc.put("cmdType", payload.get("cmdType"));
        if (payload.get("cmdSubType") != null) doc.put("cmdSubType", payload.get("cmdSubType"));
        if (payload.get("cmdType") != null && payload.get("cmdSubType") != null) {
            doc.put("eventCode", payload.get("cmdType") + "/" + payload.get("cmdSubType"));
        }
        if (payload.get("contentHex") != null) doc.put("contentHex", payload.get("contentHex"));
        if (payload.get("commandId") != null) doc.put("protocolCommandId", payload.get("commandId"));
        if (payload.get("commandIdHex") != null) doc.put("commandIdHex", payload.get("commandIdHex"));
        Object frameHex = payload.get("frameHex");
        if (frameHex instanceof String && !((String) frameHex).isBlank()) {
            String rawHex = ((String) frameHex).replaceAll("\\s+", "").toUpperCase();
            doc.put("rawPayloadHex", rawHex);
            doc.put("rawByteLength", rawHex.length() / 2);
            doc.put("parseStatus", "OK");
        } else {
            doc.put("parseStatus", "NOT_BUILT");
        }
        doc.put("publishStatus", "NOT_PUBLISHED");
        doc.put("processingStatus", "COMMAND_ACCEPTED");
        doc.put("businessStatus", "PENDING");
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
                     UplinkEventContext context, String mqttIngressId, int index, int count) {
        if (!enabled) return null;
        Document doc = base("UP", "UPLINK_FRAME");
        doc.put("sourceClient", "GATEWAY");
        doc.put("sourceType", "DEVICE");
        doc.put("sourceChannel", "DEVICE");
        doc.put("topic", message.getTopic());
        doc.put("productKey", message.getProductKey());
        doc.put("mqttIngressId", mqttIngressId);
        doc.put("frameIndex", index);
        doc.put("frameCount", count);
        doc.put("mqttQos", message.getQos());
        doc.put("retain", message.isRetained());
        doc.put("receivedAt", Date.from(message.getReceivedAt()));
        doc.put("rawMqttPayloadHex", message.getPayloadAsHex());
        // frame carries the exact original 0x51 bytes; decoded configuration values are also retained in MongoDB.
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
        // Match the exact simulator record by MQTT5 User Property, topic and byte fingerprint.
        // This marks every frame in a multi-frame packet and makes the mode authoritative in MongoDB.
        String simulationIngestId = message.getUserProperties().get("x-nexloko-simulation-id");
        if (simulationIngestId != null && !simulationIngestId.isBlank()) {
            Document simulation = repository.claimSimulationById(environmentName(), message.getTopic(),
                    sha256(message.getPayload()), simulationIngestId, doc.getString("ingestId"), mqttIngressId);
            if (simulation == null) {
                throw exception(HOTEL_GATEWAY_LOG_CAPTURE_216);
            }
            String simulationMode = normalizeSimulationMode(simulation.getString("simulationMode"));
            doc.put("simulation", true);
            doc.put("simulationMode", simulationMode);
            doc.put("simulationIngestId", simulationIngestId);
            boolean simulationDuplicate = Boolean.TRUE.equals(simulation.getBoolean("simulationMatched"))
                    && !java.util.Objects.equals(mqttIngressId, simulation.getString("matchedMqttIngressId"));
            doc.put("simulationDuplicate", simulationDuplicate);
            context.setSimulationDuplicate(simulationDuplicate);
            doc.put("sourceType", "DEBUG");
            doc.put("sourceChannel", "PC_DEBUG_SIMULATED");
            doc.put("sourceClient", "PC_DEBUG_SIMULATED");
            context.setSimulated(true);
            context.setSimulationMode(simulationMode);
            context.setSimulationIngestId(simulationIngestId);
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

    public void upSimulationOnly(String ingestId, String gatewayMac) {
        patchSimulationSkip(ingestId, gatewayMac, "SIMULATION_ONLY");
    }

    public void upSimulationDuplicate(String ingestId, String gatewayMac) {
        patchSimulationSkip(ingestId, gatewayMac, "SIMULATION_DUPLICATE");
    }

    private void patchSimulationSkip(String ingestId, String gatewayMac, String status) {
        if (!enabled || ingestId == null) return;
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("processingStatus", status);
        values.put("businessStatus", "NOT_EXECUTED");
        values.put("correlationStatus", "NOT_EXPECTED");
        values.put("processedAt", Date.from(Instant.now()));
        Document scope = new Document();
        applyGatewayScope(scope, gatewayMac);
        values.putAll(scope);
        repository.patch(ingestId, values);
    }

    private void applyGatewayScope(Document doc, String gatewayMac) {
        if (doc == null || gatewayMac == null || roomDeviceBindMapper == null) return;
        try {
            RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByDeviceMac(gatewayMac);
            if (bind == null || bind.getStoreId() == null) {
                doc.put("scopeType", "UNASSIGNED");
                return;
            }
            doc.put("storeId", bind.getStoreId());
            if (bind.getRoomId() != null) doc.put("roomId", bind.getRoomId());
            if (bind.getId() != null) doc.put("bindId", bind.getId());
            if (bind.getDeviceId() != null) doc.put("deviceId", bind.getDeviceId());
            if (bind.getDeviceType() != null) doc.put("deviceType", bind.getDeviceType());
            doc.put("scopeType", "ASSIGNED");
        } catch (RuntimeException failure) {
            log.warn("[gateway-audit][SCOPE_RESOLVE_FAILED][gatewayMac={}]", gatewayMac, failure);
            doc.put("scopeType", "UNASSIGNED");
        }
    }

    public void upFailure(String ingestId, RuntimeException error) {
        if (!enabled || ingestId == null) return;
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("processingStatus", "FAILED");
        values.put("errorStage", "BUSINESS_DISPATCH");
        values.put("errors", Collections.singletonList(error.getClass().getSimpleName()));
        repository.patch(ingestId, values);
    }

    public void invalidUp(LklMqttMessage message, RuntimeException error) {
        if (!enabled) return;
        Document doc = base("UP", "INVALID_UPLINK");
        doc.put("topic", message.getTopic());
        doc.put("sourceClient", "GATEWAY");
        doc.put("sourceType", "DEVICE");
        doc.put("sourceChannel", "DEVICE");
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
        doc.put("errors", Collections.singletonList(error.getClass().getSimpleName()));
        save(doc);
    }

    public String heartbeatAck(UplinkEventContext context, String topic, String payload, int qos) {
        if (!enabled) return null;
        Document doc = base("DOWN", "HEARTBEAT_ACK");
        doc.put("sourceClient", "SYSTEM");
        doc.put("sourceType", "SYSTEM");
        doc.putAll(GatewayAuditContextResolver.resolve("SYSTEM"));
        doc.put("sourceChannel", "SYSTEM");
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

    /** Audit hook used by the optional Kafka-to-MQTT bridge. */
    @Override
    public String beforePublish(String topic, byte[] payload, int qos, boolean retained,
                                String sourceChannel, String sourceReference, Map<String, String> metadata) {
        if (!enabled) return null;
        Document doc = base("DOWN", "DOWNLINK_ATTEMPT");
        doc.putAll(GatewayAuditContextResolver.resolve(sourceChannel));
        if (metadata != null) {
            for (String key : Arrays.asList("externalAppId", "operatorId", "operatorName", "anonymousAccess", "authMode",
                    "requestId", "requestUri", "clientIp", "storeId", "roomId", "deviceId")) {
                if (metadata.containsKey(key)) doc.put(key, metadata.get(key));
            }
            if (!doc.containsKey("externalAppId") && metadata.containsKey("appId")) {
                doc.put("externalAppId", metadata.get("appId"));
            }
        }
        doc.put("sourceChannel", firstNonBlank(doc.getString("sourceChannel"), "KAFKA_BRIDGE"));
        doc.put("sourceClient", doc.getString("sourceChannel"));
        doc.put("sourceType", Arrays.asList("PC", "PC_DEBUG", "B_APP", "C_APP", "APP", "THIRD_PARTY")
                .contains(doc.getString("sourceChannel")) ? "BUSINESS" : "SYSTEM");
        doc.put("sourceReference", firstNonBlank(sourceReference, metadata == null ? null : metadata.get("sourceReference")));
        doc.put("commandNo", sourceReference);
        doc.put("topic", topic);
        doc.put("mqttQos", qos);
        doc.put("retain", retained);
        doc.put("rawPayloadHex", LklHexUtils.toHex(payload));
        doc.put("rawByteLength", payload == null ? 0 : payload.length);
        doc.put("publishStatus", "PUBLISHING");
        doc.put("businessStatus", "PENDING");
        try {
            com.nexloko.lkl.framework.iot.core.LklMqttTopicInfo topicInfo = LklMqttTopicParser.parse(topic);
            doc.put("productKey", topicInfo.getProductKey());
            doc.put("gatewayMac", topicInfo.getDeviceMac());
            applyGatewayScope(doc, topicInfo.getDeviceMac());
            if (payload != null) {
                LklGatewayMqttFrame frame = LklGatewayMqttFrameCodec.parseDownlink(payload);
                doc.put("frameKind", "PROTOCOL_50");
                doc.put("cmdType", frame.getCommandTypeHex());
                doc.put("cmdSubType", frame.getCommandSubTypeHex());
                doc.put("eventCode", frame.getCommandTypeHex() + "/" + frame.getCommandSubTypeHex());
                doc.put("protocolCommandId", frame.getCommandId());
                doc.put("commandIdHex", frame.getCommandIdHex());
                doc.put("contentHex", frame.getContentHex());
                LklGatewayDownlinkContentParser.DecodedContent decoded =
                        LklGatewayDownlinkContentParser.parseForAudit(frame.getCommandType(), frame.getCommandSubType(), frame.getContent());
                doc.put("commandName", decoded.getCommandName());
                doc.put("decoded", decoded.getFields());
                doc.put("warnings", decoded.getWarnings());
                doc.put("parseStatus", "OK");
            }
        } catch (RuntimeException parseError) {
            doc.put("parseStatus", "PARTIAL");
            doc.put("errors", Collections.singletonList(parseError.getClass().getSimpleName()));
        }
        return save(doc);
    }

    @Override
    public void afterPublish(String ingestId, String publishStatus, String errorCode) {
        downResult(ingestId, publishStatus, errorCode);
    }

    @SuppressWarnings({"unchecked", "unchecked"})
    private void copyBusinessMetadata(Document doc, Map<String, Object> payload) {
        if (doc == null || payload == null) return;
        Object value = payload.get("businessMetadata");
        if (!(value instanceof Map)) return;
        Map<String, Object> metadata = (Map<String, Object>) value;
        if (metadata.get("batchId") != null) doc.put("businessBatchId", metadata.get("batchId"));
        if (metadata.get("batchType") != null) doc.put("businessBatchType", metadata.get("batchType"));
        if (metadata.get("batchStep") != null) doc.put("businessBatchStep", metadata.get("batchStep"));
    }

    private Map<String, Object> parseJsonMap(String json) {
        if (json == null || json.isBlank()) return new LinkedHashMap<>();
        try {
            Map<String, Object> parsed = JsonUtils.parseObject(json, Map.class);
            return parsed == null ? new LinkedHashMap<>() : new LinkedHashMap<>(parsed);
        } catch (RuntimeException ignored) {
            return new LinkedHashMap<>();
        }
    }

    private String sha256(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes == null ? new byte[0] : bytes);
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte value : digest) hex.append(String.format("%02x", value & 0xff));
            return hex.toString();
        } catch (NoSuchAlgorithmException impossible) {
            throw exceptionWithCause(HOTEL_GATEWAY_LOG_CAPTURE_217, impossible);
        }
    }

    private String normalizeSimulationMode(String value) {
        return "BUSINESS_FLOW".equalsIgnoreCase(value) ? "BUSINESS_FLOW" : "OBSERVE_ONLY";
    }

    private String firstNonBlank(String first, String fallback) {
        return first == null || first.trim().isEmpty() ? fallback : first.trim();
    }
}
