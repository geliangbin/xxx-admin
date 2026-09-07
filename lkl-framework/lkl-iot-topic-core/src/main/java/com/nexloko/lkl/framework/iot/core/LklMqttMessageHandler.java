package com.nexloko.lkl.framework.iot.core;

public interface LklMqttMessageHandler {

    boolean supports(LklMqttMessage message);

    void handle(LklMqttMessage message);
}

