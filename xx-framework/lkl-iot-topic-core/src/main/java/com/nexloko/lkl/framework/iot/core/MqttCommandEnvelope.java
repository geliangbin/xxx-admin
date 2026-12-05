package com.nexloko.lkl.framework.iot.core;

import java.time.Instant;
import java.util.UUID;

public class MqttCommandEnvelope {
    private String requestId = UUID.randomUUID().toString();
    private String command;
    private String payloadJson;
    private long timestamp = Instant.now().toEpochMilli();

    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public String getCommand() { return command; }
    public void setCommand(String command) { this.command = command; }
    public String getPayloadJson() { return payloadJson; }
    public void setPayloadJson(String payloadJson) { this.payloadJson = payloadJson; }
    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
}
