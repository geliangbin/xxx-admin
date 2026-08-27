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
        // C3/01、C3/02 可能包含WIFI密码/F0密钥；解析后的敏感字段已脱敏，原始HEX也不再进入日志/数据库。
        if (Integer.valueOf(0xC3).equals(context.logType)
                && (Integer.valueOf(0x01).equals(context.logSubType) || Integer.valueOf(0x02).equals(context.logSubType))) {
            context.contentHex = "<REDACTED>";
            context.rawPayloadHex = "<REDACTED>";
        }
        if (!Boolean.TRUE.equals(context.topicGatewayMacMatched)) {
            context.warnings.add("Topic中的gatewayMac与51帧内gatewayMac不一致");
        }
        return context;
    }

    /** 生成单行结构化日志；后续写库时可以直接复用这个字段集合。 */
    public Map<String, Object> toLogMap() {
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
        result.put("contentHex", contentHex);
        result.put("decoded", payload == null ? new LinkedHashMap<>() : new LinkedHashMap<>(payload));
        result.put("warnings", warnings == null ? new ArrayList<>() : new ArrayList<>(warnings));
        result.put("commandAckMatched", commandAckMatched);
        result.put("matchedCommandNo", matchedCommandNo);
        result.put("rawPayloadHex", rawPayloadHex);
        result.put("receiveTime", reportTime);
        return result;
    }
}
