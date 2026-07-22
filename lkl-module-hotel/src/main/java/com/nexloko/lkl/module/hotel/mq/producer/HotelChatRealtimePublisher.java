package com.nexloko.lkl.module.hotel.mq.producer;

import com.nexloko.lkl.framework.mq.redis.core.RedisMQTemplate;
import com.nexloko.lkl.module.hotel.commont.HotelChatWebSocket;
import com.nexloko.lkl.module.hotel.mq.message.HotelChatRealtimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 客需聊天跨节点事件发布器。
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class HotelChatRealtimePublisher {

    private final RedisMQTemplate redisMQTemplate;

    public void publishToHotel(Long storeId, String messageJson) {
        HotelChatRealtimeMessage message = new HotelChatRealtimeMessage()
                .setRole(HotelChatRealtimeMessage.ROLE_HOTEL)
                .setStoreId(storeId)
                .setMessageJson(messageJson);
        publish(message);
    }

    public void publishToGuest(Long storeId, Long orderId, String phone, String messageJson) {
        HotelChatRealtimeMessage message = new HotelChatRealtimeMessage()
                .setRole(HotelChatRealtimeMessage.ROLE_GUEST)
                .setStoreId(storeId)
                .setOrderId(orderId)
                .setPhone(phone)
                .setMessageJson(messageJson);
        publish(message);
    }

    private void publish(HotelChatRealtimeMessage message) {
        try {
            redisMQTemplate.send(message);
        } catch (RuntimeException ex) {
            // Redis 临时异常时至少保证当前节点仍可收到，HTTP 轮询会负责最终一致性。
            log.error("【客需聊天WS】Redis 广播失败，降级为当前节点本地推送，message={}", message, ex);
            if (HotelChatRealtimeMessage.ROLE_HOTEL.equals(message.getRole())) {
                HotelChatWebSocket.pushToHotelLocal(message.getStoreId(), message.getMessageJson());
            } else {
                HotelChatWebSocket.pushToGuestLocal(message.getStoreId(), message.getOrderId(),
                        message.getPhone(), message.getMessageJson());
            }
        }
    }
}
