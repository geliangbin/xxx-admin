package com.nexloko.lkl.module.hotel.service.iot.status;

/**
 * EMQX Rule Engine 客户端上下线事件转发后的平台管理 Topic。
 *
 * <p>注意：这里是 Rule Engine Republish 出来的普通业务 Topic，
 * 不是 EMQX 内部的 $events，也不是 $SYS。</p>
 */
public final class EmqxClientStatusTopics {

    private EmqxClientStatusTopics() {
    }

    /** 客户端上线事件：$events/client/connected -> Republish。 */
    public static final String CLIENT_CONNECTED =
            "sys/lkl-platform/emqx/client/connected";

    /** 客户端离线事件：$events/client/disconnected -> Republish。 */
    public static final String CLIENT_DISCONNECTED =
            "sys/lkl-platform/emqx/client/disconnected";

    /** 单实例订阅。 */
    public static final String CLIENT_STATUS =
            "sys/lkl-platform/emqx/client/+";

    /** 多实例部署时可改为共享订阅，避免多台 lkl-server 重复消费同一条状态事件。 */
    public static final String SHARED_CLIENT_STATUS =
            "$share/lkl-emqx-status/sys/lkl-platform/emqx/client/+";

    public static boolean isConnectedTopic(String topic) {
        return CLIENT_CONNECTED.equals(topic);
    }

    public static boolean isDisconnectedTopic(String topic) {
        return CLIENT_DISCONNECTED.equals(topic);
    }
}
