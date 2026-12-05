package com.nexloko.lkl.framework.iot.core;

/**
 * MQTT 连接状态监听器。
 *
 * <p>业务方可以实现该接口，把后台 MQTT 客户端的连接、断开、失败事件同步到日志、告警或设备在线状态表。</p>
 */
public interface LklMqttConnectionListener {

    /**
     * 客户端连接成功。
     */
    default void onConnected(String clientId) {
    }

    /**
     * 客户端主动或被动断开。
     */
    default void onDisconnected(String clientId, Throwable cause) {
    }

    /**
     * 客户端连接失败。
     */
    default void onConnectFailed(String clientId, Throwable cause) {
    }
}
