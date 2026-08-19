package com.nexloko.lkl.module.hotel.service.iot.status;

/**
 * EMQX 客户端上下线事件业务处理。
 */
public interface EmqxClientStatusService {

    /**
     * 处理客户端上线事件。
     *
     * @param event EMQX connected 事件
     */
    void handleConnected(EmqxClientStatusEvent event);

    /**
     * 处理客户端离线事件。
     *
     * @param event EMQX disconnected 事件
     */
    void handleDisconnected(EmqxClientStatusEvent event);
}
