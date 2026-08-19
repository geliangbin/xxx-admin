package com.nexloko.lkl.framework.iot.core;

public enum MqttProtocolVersion {
    MQTT_3_1_1(3), MQTT_5_0(5);
    private final int code;
    MqttProtocolVersion(int code) { this.code = code; }
    public int getCode() { return code; }
}
