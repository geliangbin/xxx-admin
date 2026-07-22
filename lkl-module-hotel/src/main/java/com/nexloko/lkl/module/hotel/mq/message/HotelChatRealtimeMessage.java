package com.nexloko.lkl.module.hotel.mq.message;

import com.nexloko.lkl.framework.mq.redis.core.pubsub.AbstractRedisChannelMessage;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 酒店客需聊天实时广播消息。
 *
 * 使用 Redis Pub/Sub 把任意应用节点产生的事件广播到全部后端节点，
 * 每个节点再投递给自己 JVM 内维护的 WebSocket Session。
 */
@Data
@Accessors(chain = true)
public class HotelChatRealtimeMessage extends AbstractRedisChannelMessage {

    /** 管理端连接 */
    public static final String ROLE_HOTEL = "hotel";

    /** 客人端连接 */
    public static final String ROLE_GUEST = "guest";

    private String role;
    private Long storeId;
    private Long orderId;
    private String phone;
    private String messageJson;
}
