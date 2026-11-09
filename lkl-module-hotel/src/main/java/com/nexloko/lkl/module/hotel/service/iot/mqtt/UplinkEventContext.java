package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import com.nexloko.lkl.framework.iot.core.LklMqttMessage;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import lombok.Data;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Data
public class UplinkEventContext {

    private String topic;
    private String productKey;
    private String topicGatewayMac;
    private String gatewayMac;
    private Boolean topicGatewayMacMatched;
    /** 原始0x51报文头4字节，保持原样，不随协议标准化而改变。 */
    private Long wireSeconds;
    /** 所有0x51帧头统一为CHINA_UTC_PLUS_8；保留实际原始值。 */
    private String timeEncoding;
    private Long utcSeconds;
    private String utcTime;
    /** 设备上报北京时间(年月日时分秒)，不再次加8小时。 */
    private String chinaTime;
    private Long logId;
    private String logIdHex;
    private Integer logType;
    private String logTypeHex;
    private Integer logSubType;
    private String logSubTypeHex;
    private String eventName;
    private String category;
    private LocalDateTime reportTime;
    private Integer contentLength;
    private String contentHex;
    private String rawPayloadHex;
    /** MQTT 传输层实际 QoS；发布端 QoS0 时，即使订阅端配置 QoS1，实际仍按 QoS0 交付。 */
    private Integer mqttQos;
    private Boolean mqttRetained;
    /** 当前 MQTT 连接会话作用域，用于同一会话内心跳 ACK 幂等。由落库服务按 connected_at 计算。 */
    private Long mqttSessionEpoch;
    /** 当前 lkl-server MQTT 客户端真正收到该消息的时间，用于区分“设备打印publish”与“后台已入站”。 */
    private String mqttReceivedAt;
    private Map<String, Object> payload;
    private List<String> warnings;
    private Boolean commandAckMatched;
    private String matchedCommandNo;
    /** Internal audit correlation across ingress -> ACK/business processing; not sourced from the device. */
    private String auditIngestId;
    private Boolean simulated = false;
    private String simulationMode;
    private String simulationIngestId;
    private Boolean simulationDuplicate = false;

    public static UplinkEventContext from(LklMqttMessage message,
                                          LklGatewayMqttFrame frame,
                                          UplinkEventCategoryResolver resolver) {
        UplinkEventContext context = new UplinkEventContext();
        context.topic = message == null ? null : message.getTopic();
        context.productKey = message == null ? null : message.getProductKey();
        context.topicGatewayMac = message == null ? null : message.getDeviceMac();
        context.gatewayMac = frame.getGatewayMac();
        context.topicGatewayMacMatched = Objects.equals(context.topicGatewayMac, context.gatewayMac);
        context.logId = frame.getLogId();
        context.logIdHex = frame.getLogIdHex();
        context.logType = frame.getCommandType();
        context.logTypeHex = frame.getCommandTypeHex();
        context.logSubType = frame.getCommandSubType();
        context.logSubTypeHex = frame.getCommandSubTypeHex();
        context.category = resolver.resolve(context.logType, context.logSubType);
        context.reportTime = LocalDateTime.now(ZoneId.of("Asia/Shanghai"));
        context.contentLength = frame.getContentLength();
        context.contentHex = frame.getContentHex();
        context.rawPayloadHex = frame.getRawPayloadHex();
        context.mqttQos = message == null ? null : message.getQos();
        context.mqttRetained = message == null ? null : message.isRetained();
        context.mqttReceivedAt = message == null || message.getReceivedAt() == null
                ? null : message.getReceivedAt().toString();

        LklGatewayUplinkContentParser.DecodedContent decoded =
                LklGatewayUplinkContentParser.parse(context.logType, context.logSubType, frame.getContent());
        context.eventName = decoded.getEventName();
        context.payload = decoded.getFields();
        context.warnings = decoded.getWarnings();
        GatewayUplinkTimeResolver.ResolvedTime normalized = GatewayUplinkTimeResolver.resolve(
                frame.getUtcSeconds(), context.logType, context.logSubType, context.payload);
        context.wireSeconds = normalized.getWireSeconds();
        context.timeEncoding = normalized.getTimeEncoding();
        context.utcSeconds = normalized.getUtcSeconds();
        context.utcTime = normalized.getUtcTime();
        context.chinaTime = normalized.getChinaTime();
        if (context.utcSeconds == null && context.wireSeconds != null) {
            context.warnings.add("设备0x51北京时间编码非法，无法转换为标准UTC，业务时间使用服务器接收时间");
        }
        // 回显业务内容仍需与帧头分开校验，不能因为两个字段相等就认为设备系统时钟已校准。
        if (context.logType == 0xC2 && context.logSubType == 0x03 && context.payload != null
                && context.payload.get("wireSeconds") instanceof Number && context.wireSeconds != null) {
            long echoWire = ((Number) context.payload.get("wireSeconds")).longValue();
            if (Math.abs(echoWire - context.wireSeconds) > 5L) {
                context.warnings.add("C2/03上行帧头北京时间与对时回显内容偏差超过5秒");
            }
        }
        // 原始 F0/02、F0/09 配置完整保留在持久化对象中；toSafeLogMap 仅用于应用日志输出。
        if (!Boolean.TRUE.equals(context.topicGatewayMacMatched)) {
            context.warnings.add("Topic中的gatewayMac与51帧内gatewayMac不一致");
        }
        return context;
    }

    /**
     * 生成持久化/API 使用的完整结构。
     *
     * <p>F0/02 WiFi 密码按联调需求保留真实值，供“回复详情”查看；
     * 该方法不得直接用于 INFO/WARN 日志。</p>
     */
    public Map<String, Object> toPersistenceMap() {
        Map<String, Object> result = baseMap();
        result.put("contentHex", contentHex);
        result.put("decoded", payload == null ? new LinkedHashMap<>() : deepCopyMap(payload));
        result.put("rawPayloadHex", rawPayloadHex);
        return result;
    }

    /**
     * 生成服务器日志使用的安全结构。
     *
     * <p>页面允许展示 F0/02 真实密码，但服务端 INFO/WARN 日志不输出密码、contentHex、rawPayloadHex。</p>
     */
    public Map<String, Object> toSafeLogMap() {
        Map<String, Object> result = baseMap();
        boolean sensitiveConfig = containsF0Configuration("02") || containsF0Configuration("09");
        result.put("contentHex", sensitiveConfig ? "<REDACTED:SENSITIVE_F0_CONFIGURATION>" : contentHex);
        Map<String, Object> decoded = payload == null ? new LinkedHashMap<>() : deepCopyMap(payload);
        redactSensitiveConfiguration(decoded.get("configuration"));
        Object configurations = decoded.get("configurations");
        if (configurations instanceof List) {
            for (Object item : (List<?>) configurations) redactSensitiveConfiguration(item);
        }
        result.put("decoded", decoded);
        result.put("rawPayloadHex", sensitiveConfig ? "<REDACTED:SENSITIVE_F0_CONFIGURATION>" : rawPayloadHex);
        return result;
    }

    /** 兼容旧调用：默认返回安全日志结构，禁止密码意外进入普通日志。 */
    public Map<String, Object> toLogMap() {
        return toSafeLogMap();
    }

    private Map<String, Object> baseMap() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("topic", topic);
        result.put("productKey", productKey);
        result.put("topicGatewayMac", topicGatewayMac);
        result.put("gatewayMac", gatewayMac);
        result.put("topicGatewayMacMatched", topicGatewayMacMatched);
        result.put("wireSeconds", wireSeconds);
        result.put("timeEncoding", timeEncoding);
        result.put("utcSeconds", utcSeconds);
        result.put("utcTime", utcTime);
        result.put("chinaTime", chinaTime);
        result.put("logId", logId);
        result.put("logIdHex", logIdHex);
        result.put("cmdType", logTypeHex);
        result.put("cmdSubType", logSubTypeHex);
        result.put("eventName", eventName);
        result.put("eventCategory", category);
        result.put("contentLength", contentLength);
        result.put("warnings", warnings == null ? new ArrayList<>() : new ArrayList<>(warnings));
        result.put("commandAckMatched", commandAckMatched);
        result.put("matchedCommandNo", matchedCommandNo);
        result.put("mqttQos", mqttQos);
        result.put("mqttRetained", mqttRetained);
        result.put("mqttSessionEpoch", mqttSessionEpoch);
        result.put("mqttReceivedAt", mqttReceivedAt);
        result.put("receiveTime", reportTime);
        return result;
    }

    private boolean containsF0Configuration(String targetSubType) {
        if (payload == null || targetSubType == null) return false;
        Object single = payload.get("configuration");
        if (matchesF0Configuration(single, targetSubType)) return true;
        Object multiple = payload.get("configurations");
        if (multiple instanceof List) {
            for (Object item : (List<?>) multiple) {
                if (matchesF0Configuration(item, targetSubType)) return true;
            }
        }
        return false;
    }

    private static boolean matchesF0Configuration(Object value, String targetSubType) {
        if (!(value instanceof Map)) return false;
        Object type = ((Map<?, ?>) value).get("configType");
        Object subType = ((Map<?, ?>) value).get("configSubType");
        return type != null && "F0".equalsIgnoreCase(String.valueOf(type))
                && subType != null && targetSubType.equalsIgnoreCase(String.valueOf(subType));
    }

    @SuppressWarnings("unchecked")
    private static void redactSensitiveConfiguration(Object value) {
        if (!(value instanceof Map)) return;
        Map<String, Object> configuration = (Map<String, Object>) value;
        if (matchesF0Configuration(configuration, "02")) {
            configuration.put("wifiPassword", "<REDACTED>");
            configuration.put("decodedValue", "<WIFI密码已脱敏>");
            configuration.put("valueHex", "<REDACTED>");
            configuration.put("recordHex", "<REDACTED>");
        } else if (matchesF0Configuration(configuration, "09")) {
            configuration.put("readCardAKeyHex", "<REDACTED>");
            configuration.put("decodedValue", "<读卡A密钥已脱敏>");
            configuration.put("valueHex", "<REDACTED>");
            configuration.put("recordHex", "<REDACTED>");
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> deepCopyMap(Map<String, Object> source) {
        Map<String, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof Map) {
                copy.put(entry.getKey(), deepCopyMap((Map<String, Object>) value));
            } else if (value instanceof List) {
                List<Object> list = new ArrayList<>();
                for (Object item : (List<?>) value) {
                    list.add(item instanceof Map ? deepCopyMap((Map<String, Object>) item) : item);
                }
                copy.put(entry.getKey(), list);
            } else {
                copy.put(entry.getKey(), value);
            }
        }
        return copy;
    }
}
