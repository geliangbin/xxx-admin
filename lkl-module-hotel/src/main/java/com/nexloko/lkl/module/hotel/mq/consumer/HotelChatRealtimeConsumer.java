package com.nexloko.lkl.module.hotel.mq.consumer;

import com.nexloko.lkl.framework.mq.redis.core.pubsub.AbstractRedisChannelMessageListener;
import com.nexloko.lkl.module.hotel.commont.HotelChatWebSocket;
import com.nexloko.lkl.module.hotel.mq.message.HotelChatRealtimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 每个应用节点都会消费 Redis 广播，并只向本节点持有的 WebSocket 连接投递。
 */
@Component
@Slf4j
public class HotelChatRealtimeConsumer
        extends AbstractRedisChannelMessageListener<HotelChatRealtimeMessage> {

    @Override
    public void onMessage(HotelChatRealtimeMessage message) {
        if (message == null || message.getStoreId() == null || message.getMessageJson() == null) {
            log.warn("【客需聊天WS】忽略参数不完整的 Redis 广播，message={}", message);
            return;
        }

        if (HotelChatRealtimeMessage.ROLE_HOTEL.equals(message.getRole())) {
            HotelChatWebSocket.pushToHotelLocal(message.getStoreId(), message.getMessageJson());
            return;
        }

        if (HotelChatRealtimeMessage.ROLE_GUEST.equals(message.getRole())) {
            HotelChatWebSocket.pushToGuestLocal(message.getStoreId(), message.getOrderId(),
                    message.getPhone(), message.getMessageJson());
            return;
        }

        log.warn("【客需聊天WS】忽略未知角色的 Redis 广播，role={}", message.getRole());
    }
}
