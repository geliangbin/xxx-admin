package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 将严格解析后的 0x50 下行帧转换成单行结构化日志字段。 */
public class DownlinkCommandContext {

    private String commandNo;
    private String action;
    private String topic;
    private Integer qos;
    private Boolean retained;
    private String mqttProtocol;
    private Boolean mqttConnected;

    private String direction;
    private Integer frameHead;
    private String frameHeadHex;
    private String gatewayMac;
    private Long commandId;
    private String commandIdHex;
    private String commandIdSemantics;
    private Integer cmdType;
    private String cmdTypeHex;
    private Integer cmdSubType;
    private String cmdSubTypeHex;
    private String commandName;
    private String commandCategory;
    private Integer declaredContentLength;
    private Integer actualContentLength;
    private Boolean contentLengthMatched;
    private String contentHex;
    private Map<String, Object> decoded;
    private List<String> warnings;
    private Boolean downlinkTrailerPresent;
    private String checkPasswordHex;
    private String checksumHex;
    private Integer coreFrameBytes;
    private Integer trailerBytes;
    private Integer expectedPayloadBytes;
    private Integer payloadBytes;
    private Boolean payloadLengthMatched;
    private String frameLayout;
    private String rawPayloadHex;

    public void setCommandNo(String commandNo) {
        this.commandNo = commandNo;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public void setQos(Integer qos) {
        this.qos = qos;
    }

    public void setRetained(Boolean retained) {
        this.retained = retained;
    }

    public void setMqttProtocol(String mqttProtocol) {
        this.mqttProtocol = mqttProtocol;
    }

    public void setMqttConnected(Boolean mqttConnected) {
        this.mqttConnected = mqttConnected;
    }

    public Boolean getDownlinkTrailerPresent() {
        return downlinkTrailerPresent;
    }

    public String getCheckPasswordHex() {
        return checkPasswordHex;
    }

    public String getChecksumHex() {
        return checksumHex;
    }

    public Integer getTrailerBytes() {
        return trailerBytes;
    }

    public Integer getPayloadBytes() {
        return payloadBytes;
    }

    public Boolean getPayloadLengthMatched() {
        return payloadLengthMatched;
    }

    public static DownlinkCommandContext from(String topic, LklGatewayMqttFrame frame) {
        if (frame == null || !frame.isDownlink()) {
            throw exception(HOTEL_DOWNLINK_COMMAND_CONTEXT_233);
        }
        DownlinkCommandContext context = new DownlinkCommandContext();
        context.topic = topic;
        context.direction = "云端->网关";
        context.frameHead = frame.getFrameHead();
        context.frameHeadHex = frame.getFrameHeadHex();
        context.gatewayMac = frame.getGatewayMac();
        context.commandId = frame.getCommandId();
        context.commandIdHex = frame.getCommandIdHex();
        context.commandIdSemantics = "opaque-uint32-correlation-id";
        context.cmdType = frame.getCommandType();
        context.cmdTypeHex = frame.getCommandTypeHex();
        context.cmdSubType = frame.getCommandSubType();
        context.cmdSubTypeHex = frame.getCommandSubTypeHex();
        context.declaredContentLength = frame.getContentLength();
        context.actualContentLength = frame.getContent().length;
        context.contentLengthMatched = context.declaredContentLength.equals(context.actualContentLength);
        context.contentHex = frame.getContentHex();

        LklGatewayDownlinkContentParser.DecodedContent decodedContent =
                LklGatewayDownlinkContentParser.parse(
                        frame.getCommandType(), frame.getCommandSubType(), frame.getContent());
        context.commandName = decodedContent.getCommandName();
        context.commandCategory = decodedContent.getCategory();
        context.decoded = decodedContent.getFields();
        context.warnings = decodedContent.getWarnings();
        boolean sensitive = Boolean.TRUE.equals(context.decoded.get("sensitive"));
        if (sensitive) {
            context.contentHex = "<REDACTED>";
        }

        context.downlinkTrailerPresent = frame.hasDownlinkTrailer();
        context.checkPasswordHex = frame.getCheckPasswordHex();
        context.checksumHex = frame.getChecksumHex();
        context.coreFrameBytes = LklGatewayMqttFrameCodec.DOWNLINK_CORE_FIXED_BYTES
                + context.actualContentLength;
        context.trailerBytes = frame.hasDownlinkTrailer()
                ? LklGatewayMqttFrameCodec.DOWNLINK_TRAILER_BYTES : 0;
        context.expectedPayloadBytes = context.coreFrameBytes + context.trailerBytes;
        context.payloadBytes = frame.getRawPayload().length;
        context.payloadLengthMatched = context.expectedPayloadBytes.equals(context.payloadBytes);
        context.frameLayout = buildFrameLayout(frame, sensitive);
        context.rawPayloadHex = sensitive ? "<REDACTED>" : frame.getRawPayloadHex();
        return context;
    }

    /** 生成单行 JSON 日志使用的有序字段。 */
    public Map<String, Object> toLogMap() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("commandNo", commandNo);
        result.put("action", action);
        result.put("topic", topic);
        result.put("qos", qos);
        result.put("retained", retained);
        result.put("mqttProtocol", mqttProtocol);
        result.put("mqttConnected", mqttConnected);
        result.put("direction", direction);
        result.put("frameHead", frameHeadHex == null ? null : "0x" + frameHeadHex);
        result.put("gatewayMac", gatewayMac);
        result.put("commandId", commandId);
        result.put("commandIdHex", commandIdHex == null ? null : "0x" + commandIdHex);
        result.put("commandIdSemantics", commandIdSemantics);
        result.put("cmdType", cmdTypeHex == null ? null : "0x" + cmdTypeHex);
        result.put("cmdSubType", cmdSubTypeHex == null ? null : "0x" + cmdSubTypeHex);
        result.put("commandCategory", commandCategory);
        result.put("commandName", commandName);
        result.put("declaredContentLength", declaredContentLength);
        result.put("actualContentLength", actualContentLength);
        result.put("contentLengthMatched", contentLengthMatched);
        result.put("contentHex", contentHex);
        result.put("decoded", decoded == null ? new LinkedHashMap<>() : new LinkedHashMap<>(decoded));
        result.put("warnings", warnings == null ? new ArrayList<>() : new ArrayList<>(warnings));
        result.put("downlinkTrailerPresent", downlinkTrailerPresent);
        result.put("checkPasswordHex", checkPasswordHex);
        result.put("checksumHex", checksumHex);
        result.put("coreFrameBytes", coreFrameBytes);
        result.put("trailerBytes", trailerBytes);
        result.put("expectedPayloadBytes", expectedPayloadBytes);
        result.put("payloadBytes", payloadBytes);
        result.put("payloadLengthMatched", payloadLengthMatched);
        result.put("frameLayout", frameLayout);
        result.put("rawPayloadHex", rawPayloadHex);
        return result;
    }

    private static String buildFrameLayout(LklGatewayMqttFrame frame, boolean sensitive) {
        StringBuilder layout = new StringBuilder(192);
        layout.append("head=").append(frame.getFrameHeadHex()).append("(1B)")
                .append("|gatewayMac=").append(frame.getGatewayMac()).append("(6B)")
                .append("|commandId=").append(frame.getCommandIdHex()).append("(4B)")
                .append("|cmdType=").append(frame.getCommandTypeHex()).append("(1B)")
                .append("|cmdSubType=").append(frame.getCommandSubTypeHex()).append("(1B)")
                .append("|contentLength=").append(String.format("%02X", frame.getContentLength())).append("(1B)")
                .append("|content=").append(sensitive ? "<REDACTED>" : frame.getContentHex()).append('(')
                .append(frame.getContentLength()).append("B)");
        if (frame.hasDownlinkTrailer()) {
            layout.append("|checkPassword=").append(frame.getCheckPasswordHex()).append("(3B)")
                    .append("|checksum=").append(frame.getChecksumHex()).append("(1B)");
        } else {
            layout.append("|checkPassword=<协议不需要>|checksum=<协议不需要>");
        }
        return layout.toString();
    }
}
