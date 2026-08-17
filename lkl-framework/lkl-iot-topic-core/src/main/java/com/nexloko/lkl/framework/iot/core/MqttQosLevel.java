package com.nexloko.lkl.framework.iot.core;

public enum MqttQosLevel {
    QOS0(0), QOS1(1), QOS2(2);
    private final int value;
    MqttQosLevel(int value) { this.value = value; }
    public int getValue() { return value; }
    public static MqttQosLevel of(int value) {
        if (value == 0) return QOS0;
        if (value == 2) return QOS2;
        return QOS1;
    }
}
