package com.nexloko.lkl.module.hotel.service.iot.status;

/**
 * EMQX 客户端状态事件类型。
 */
public enum EmqxClientEventType {

    /** MQTT Client 已连接。 */
    CONNECTED,

    /** MQTT Client 已断开。 */
    DISCONNECTED
}
