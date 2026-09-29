package com.nexloko.lkl.module.hotel.service.iot.status;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * Redis 心跳租约过期事件监听器。
 *
 * <p>Redis expired 事件只负责“唤醒”检查，绝不直接把设备改成离线；最终是否离线必须再次读取
 * iot_device_session.heartbeat_deadline_at 并执行 CAS，避免旧租约事件误杀刚收到新心跳的设备。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GatewayHeartbeatTimeoutListener implements MessageListener {

    private final GatewayHeartbeatProperties properties;
    private final GatewayHeartbeatLeaseService leaseService;
    private final GatewayHeartbeatService heartbeatService;

    @Override
    public void onMessage(Message message, byte[] pattern) {
        if (!Boolean.TRUE.equals(properties.getEnabled()) || message == null) {
            return;
        }
        String expiredKey = new String(message.getBody(), StandardCharsets.UTF_8);
        GatewayHeartbeatLeaseService.LeaseIdentity identity = leaseService.parseExpiredLeaseKey(expiredKey);
        if (identity == null) {
            return;
        }
        try {
            heartbeatService.handleLeaseExpired(identity.productKey(), identity.gatewayMac());
        } catch (RuntimeException ex) {
            log.error("[网关心跳租约][过期事件处理失败] key={}, productKey={}, gatewayMac={}",
                    expiredKey, identity.productKey(), identity.gatewayMac(), ex);
        }
    }
}
