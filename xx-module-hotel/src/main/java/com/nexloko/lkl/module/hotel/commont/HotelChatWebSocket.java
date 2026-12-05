package com.nexloko.lkl.module.hotel.commont;

import  com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.websocket.CloseReason;
import javax.websocket.OnClose;
import javax.websocket.OnError;
import javax.websocket.OnMessage;
import javax.websocket.OnOpen;
import javax.websocket.Session;
import javax.websocket.server.PathParam;
import javax.websocket.server.ServerEndpoint;
import java.io.IOException;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * 酒店客需聊天 WebSocket。
 *
 * 新连接地址：
 * 1. PC 管理后台：ws://host/ws/chat/hotel/{storeId}/0/0
 * 2. 小程序客人端：ws://host/ws/chat/guest/{storeId}/{orderId}/{phone}
 *
 * 为什么不能只用 phone：
 * 同一个手机号可能在不同门店、不同订单下存在聊天，如果只按 phone 推送，会出现串店、串订单问题。
 */
@Component
@ServerEndpoint("/ws/chat/{role}/{storeId}/{orderId}/{phone}")
public class HotelChatWebSocket {

    private static final Logger log = LoggerFactory.getLogger(HotelChatWebSocket.class);

    private static final String ROLE_HOTEL = "hotel";
    private static final String ROLE_GUEST = "guest";

    /** key -> sessions */
    private static final Map<String, CopyOnWriteArraySet<HotelChatWebSocket>> SESSION_MAP = new ConcurrentHashMap<>();

    private static final ScheduledExecutorService HEARTBEAT_POOL = Executors.newScheduledThreadPool(2);

    private Session session;
    private String role;
    private Long storeId;
    private Long orderId;
    private String phone;
    private String sessionKey;
    private volatile long lastPongTime = System.currentTimeMillis();
    private ScheduledFuture<?> heartbeatFuture;

    @OnOpen
    public void onOpen(Session session,
                       @PathParam("role") String role,
                       @PathParam("storeId") Long storeId,
                       @PathParam("orderId") Long orderId,
                       @PathParam("phone") String phone) throws IOException {
        this.session = session;
        this.role = safeTrim(role);
        this.storeId = storeId;
        this.orderId = orderId;
        this.phone = safeTrim(phone);

        if (!ROLE_HOTEL.equals(this.role) && !ROLE_GUEST.equals(this.role)) {
            close(session, "role非法");
            return;
        }
        if (storeId == null || storeId <= 0) {
            close(session, "storeId不能为空");
            return;
        }
        if (ROLE_GUEST.equals(this.role)) {
            if (orderId == null || orderId <= 0) {
                close(session, "orderId不能为空");
                return;
            }
            if (this.phone.length() == 0 || "0".equals(this.phone)) {
                close(session, "phone不能为空");
                return;
            }
        }

        this.sessionKey = ROLE_HOTEL.equals(this.role)
                ? hotelKey(storeId)
                : guestKey(storeId, orderId, this.phone);

        SESSION_MAP.computeIfAbsent(this.sessionKey, key -> new CopyOnWriteArraySet<>()).add(this);
        this.lastPongTime = System.currentTimeMillis();
        startHeartbeat();

        log.info("【客需聊天WS】连接成功，key={}, sessionId={}, 当前key连接数={}",
                this.sessionKey, session.getId(), SESSION_MAP.get(this.sessionKey).size());
    }

    @OnMessage
    public void onMessage(String message, Session session) {
        try {
            if (message == null || message.trim().length() == 0) {
                return;
            }
            JSONObject json = JSON.parseObject(message);
            String type = json.getString("type");
            String event = json.getString("event");
            if ("pong".equalsIgnoreCase(type) || "PONG".equalsIgnoreCase(event)) {
                this.lastPongTime = System.currentTimeMillis();
                return;
            }
            //log.info("【客需聊天WS】收到客户端消息，key={}, message={}", this.sessionKey, message);
        } catch (Exception e) {
            log.warn("【客需聊天WS】解析客户端消息失败，message={}", message, e);
        }
    }

    @OnClose
    public void onClose(Session session, CloseReason reason) {
        removeCurrentSession();
        log.info("【客需聊天WS】连接关闭，key={}, sessionId={}, reason={}",
                this.sessionKey, session == null ? null : session.getId(), reason);
    }

    @OnError
    public void onError(Session session, Throwable error) {
        log.warn("【客需聊天WS】连接异常，key={}, sessionId={}",
                this.sessionKey, session == null ? null : session.getId(), error);
        removeCurrentSession();
    }

    /**
     * 只向当前 JVM 节点持有的管理端 Session 投递。
     * 跨节点广播统一由 HotelChatRealtimePublisher + Redis Pub/Sub 负责。
     *
     * @return 实际找到的在线连接数量，便于日志和问题排查
     */
    public static int pushToHotelLocal(Long storeId, String messageJson) {
        if (storeId == null || storeId <= 0) {
            log.warn("【客需聊天WS】pushToHotelLocal失败，storeId为空，message={}", messageJson);
            return 0;
        }
        return push(hotelKey(storeId), messageJson);
    }

    /** 只向当前 JVM 节点持有的客人端 Session 投递。 */
    public static int pushToGuestLocal(Long storeId, Long orderId, String phone, String messageJson) {
        if (storeId == null || storeId <= 0 || orderId == null || orderId <= 0
                || phone == null || phone.trim().length() == 0) {
            log.warn("【客需聊天WS】pushToGuestLocal失败，参数不完整，storeId={}, orderId={}, phone={}, message={}",
                    storeId, orderId, phone, messageJson);
            return 0;
        }
        return push(guestKey(storeId, orderId, phone), messageJson);
    }

    /**
     * 兼容旧代码。新业务代码不得直接调用该方法，否则多实例部署时只会推到当前节点。
     */
    @Deprecated
    public static int pushToHotel(Long storeId, String messageJson) {
        return pushToHotelLocal(storeId, messageJson);
    }

    /** 兼容旧代码，新业务代码请通过 Redis 发布器发送。 */
    @Deprecated
    public static int pushToGuest(Long storeId, Long orderId, String phone, String messageJson) {
        return pushToGuestLocal(storeId, orderId, phone, messageJson);
    }

    private static int push(String key, String messageJson) {
        Set<HotelChatWebSocket> sessions = SESSION_MAP.get(key);
        if (sessions == null || sessions.isEmpty()) {
            log.info("【客需聊天WS】当前无人在线，key={}", key);
            return 0;
        }

        int delivered = 0;
        for (HotelChatWebSocket socket : sessions) {
            if (socket.sendText(messageJson)) {
                delivered++;
            }
        }
        log.info("【客需聊天WS】推送完成，key={}, online={}, delivered={}", key, sessions.size(), delivered);
        return delivered;
    }

    private boolean sendText(String text) {
        try {
            if (session != null && session.isOpen()) {
                session.getAsyncRemote().sendText(text);
                return true;
            }
        } catch (Exception e) {
            log.warn("【客需聊天WS】发送消息失败，key={}", this.sessionKey, e);
            removeCurrentSession();
        }
        return false;
    }

    private void startHeartbeat() {
        stopHeartbeat();
        heartbeatFuture = HEARTBEAT_POOL.scheduleAtFixedRate(() -> {
            try {
                long now = System.currentTimeMillis();
                if (now - lastPongTime > 70_000L) {
                    log.warn("【客需聊天WS】心跳超时，关闭连接，key={}, sessionId={}", sessionKey, session == null ? null : session.getId());
                    close(session, "心跳超时");
                    removeCurrentSession();
                    return;
                }
                JSONObject ping = new JSONObject();
                ping.put("event", "PING");
                ping.put("type", "ping");
                ping.put("time", now);
                sendText(ping.toJSONString());
            } catch (Exception e) {
                log.warn("【客需聊天WS】心跳发送异常，key={}", sessionKey, e);
                removeCurrentSession();
            }
        }, 25, 25, TimeUnit.SECONDS);
    }

    private void stopHeartbeat() {
        if (heartbeatFuture != null) {
            heartbeatFuture.cancel(true);
            heartbeatFuture = null;
        }
    }

    private void removeCurrentSession() {
        stopHeartbeat();
        if (sessionKey == null) {
            return;
        }
        CopyOnWriteArraySet<HotelChatWebSocket> set = SESSION_MAP.get(sessionKey);
        if (set != null) {
            set.remove(this);
            if (set.isEmpty()) {
                SESSION_MAP.remove(sessionKey);
            }
        }
    }

    private static void close(Session session, String reason) throws IOException {
        if (session != null && session.isOpen()) {
            session.close(new CloseReason(CloseReason.CloseCodes.CANNOT_ACCEPT, reason));
        }
    }

    private static String hotelKey(Long storeId) {
        return ROLE_HOTEL + ":" + storeId;
    }

    private static String guestKey(Long storeId, Long orderId, String phone) {
        return ROLE_GUEST + ":" + storeId + ":" + orderId + ":" + phone;
    }

    private static String safeTrim(String value) {
        return Objects.toString(value, "").trim();
    }
}
