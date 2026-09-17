package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import com.nexloko.lkl.framework.iot.core.LklMqttMessage;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import lombok.Data;

import java.time.LocalDateTime;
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
    private Long utcSeconds;
    private String utcTime;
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
    private Map<String, Object> payload;
    private List<String> warnings;
    private Boolean commandAckMatched;
    private String matchedCommandNo;

    public static UplinkEventContext from(LklMqttMessage message,
                                          LklGatewayMqttFrame frame,
                                          UplinkEventCategoryResolver resolver) {
        UplinkEventContext context = new UplinkEventContext();
        context.topic = message == null ? null : message.getTopic();
        context.productKey = message == null ? null : message.getProductKey();
        context.topicGatewayMac = message == null ? null : message.getDeviceMac();
        context.gatewayMac = frame.getGatewayMac();
        context.topicGatewayMacMatched = Objects.equals(context.topicGatewayMac, context.gatewayMac);
        context.utcSeconds = frame.getUtcSeconds();
        context.utcTime = frame.getUtcInstant() == null ? null : frame.getUtcInstant().toString();
        context.logId = frame.getLogId();
        context.logIdHex = frame.getLogIdHex();
        context.logType = frame.getCommandType();
        context.logTypeHex = frame.getCommandTypeHex();
        context.logSubType = frame.getCommandSubType();
        context.logSubTypeHex = frame.getCommandSubTypeHex();
        context.category = resolver.resolve(context.logType, context.logSubType);
        context.reportTime = LocalDateTime.now();
        context.contentLength = frame.getContentLength();
        context.contentHex = frame.getContentHex();
        context.rawPayloadHex = frame.getRawPayloadHex();

        LklGatewayUplinkContentParser.DecodedContent decoded =
                LklGatewayUplinkContentParser.parse(context.logType, context.logSubType, frame.getContent());
        context.eventName = decoded.getEventName();
        context.payload = decoded.getFields();
        context.warnings = decoded.getWarnings();
        // 调试台需要看到设备真实回读的 F0/02 WiFi 密码，所以该配置保留原始 0x51/contentHex。
        // 其它敏感配置（当前 F0/09 读卡A密钥）继续沿用旧策略，不允许通过调试API暴露原始值。
        if (context.payload != null && Boolean.TRUE.equals(context.payload.get("sensitive"))
                && !context.isF002WifiPasswordReadback()) {
            context.contentHex = null;
            context.rawPayloadHex = null;
        }
        // 安全边界同时由 toSafeLogMap() 控制：即使 F0/02 API 可见，INFO/WARN 日志仍然脱敏。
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
        boolean wifiPassword = isF002WifiPasswordReadback();
        result.put("contentHex", wifiPassword ? "<REDACTED:SENSITIVE_F0_02>" : contentHex);
        Map<String, Object> decoded = payload == null ? new LinkedHashMap<>() : deepCopyMap(payload);
        if (wifiPassword) {
            Object configurationObject = decoded.get("configuration");
            if (configurationObject instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> configuration = (Map<String, Object>) configurationObject;
                configuration.put("wifiPassword", "<REDACTED>");
                configuration.put("decodedValue", "<WIFI密码已脱敏>");
                configuration.put("valueHex", "<REDACTED>");
            }
        }
        result.put("decoded", decoded);
        result.put("rawPayloadHex", wifiPassword ? "<REDACTED:SENSITIVE_F0_02>" : rawPayloadHex);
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
        result.put("utcSeconds", utcSeconds);
        result.put("utcTime", utcTime);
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
        result.put("receiveTime", reportTime);
        return result;
    }

    private boolean isF002WifiPasswordReadback() {
        if (!Integer.valueOf(0xC3).equals(logType) || !Integer.valueOf(0x02).equals(logSubType) || payload == null) {
            return false;
        }
        Object configurationObject = payload.get("configuration");
        if (!(configurationObject instanceof Map)) return false;
        Object subType = ((Map<?, ?>) configurationObject).get("configSubType");
        return subType != null && "02".equalsIgnoreCase(String.valueOf(subType));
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
