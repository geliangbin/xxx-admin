package com.nexloko.lkl.module.hotel.commont;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.json.Json;
import javax.json.JsonObject;
import javax.json.JsonReader;
import javax.websocket.*;
import javax.websocket.server.PathParam;
import javax.websocket.server.ServerEndpoint;
import java.io.IOException;
import java.io.StringReader;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
@ServerEndpoint("/ws/chat/{role}/{id}")
public class HotelChatWebSocket {

    //            | 角色 | 连接 URL | 用途 |
//            |------|--------|------|
//            | 酒店前台（PC） | `ws://domain/ws/chat/hotel/123` | 接收客人发来的消息 |
//            | 客人（小程序） | `ws://domain/ws/chat/guest/13800138000` | 接收前台回复的消息 |

    //    // 客人发消息 → 推送给酒店
//HotelChatWebSocket.pushToHotel(record.getHotelId(), json);
//
//// 前台发消息 → 推送给客人
//HotelChatWebSocket.pushToGuest(dto.getPhone(), json);
    private static final Logger log = LoggerFactory.getLogger(HotelChatWebSocket.class);

    // 所有连接：key = "hotel_123" 或 "guest_13800138000"
    private static final ConcurrentHashMap<String, CopyOnWriteArraySet<HotelChatWebSocket>> sessions = new ConcurrentHashMap<>();

    // 👇 心跳调度器（静态，全局共享）
    private static final ScheduledExecutorService heartbeatScheduler = Executors.newScheduledThreadPool(5, r -> {
        Thread t = new Thread(r, "websocket-heartbeat");
        t.setDaemon(true); // 随 JVM 退出
        return t;
    });

    // 实例字段（每个连接一份）
    private String currentKey; // 如 "hotel_123"
    private Session session;
    private volatile long lastPongTime = System.currentTimeMillis(); // 最后收到 pong 的时间
    private ScheduledFuture<?> pingFuture; // 定时发送 ping 的任务
    private final AtomicBoolean closed = new AtomicBoolean(false); // 防止重复关闭

    // 心跳配置（毫秒）
    private static final long PING_INTERVAL = 30_000; // 每30秒发一次 ping
    private static final long PONG_TIMEOUT = 45_000;  // 45秒内必须收到 pong


    @OnOpen
    public void onOpen(Session session, @PathParam("role") String role, @PathParam("id") String id) {
        this.session = session;
        this.currentKey = role + "_" + id;
        this.lastPongTime = System.currentTimeMillis();

        sessions.computeIfAbsent(currentKey, k -> new CopyOnWriteArraySet<>()).add(this);
        log.info("WebSocket 连接建立: {}", currentKey);

        // 启动心跳
        startHeartbeat();
    }

    private void startHeartbeat() {
        // 取消已有任务（防止重复）
        if (pingFuture != null && !pingFuture.isDone()) {
            pingFuture.cancel(false);
        }

        // 每 PING_INTERVAL 毫秒执行一次 sendPing
        this.pingFuture = heartbeatScheduler.scheduleAtFixedRate(this::sendPing, PING_INTERVAL, PING_INTERVAL, TimeUnit.MILLISECONDS);
    }

    private void sendPing() {
        try {
            if (closed.get() || session == null || !session.isOpen()) {
                return;
            }

            // 检查是否超时未收到 pong
            if (System.currentTimeMillis() - lastPongTime > PONG_TIMEOUT) {
                log.warn("WebSocket 心跳超时，关闭连接: {}", currentKey);
                closeConnection(CloseReason.CloseCodes.GOING_AWAY.getCode(), "Heartbeat timeout");
                return;
            }

            // 发送 ping
            String pingMessage = Json.createObjectBuilder()
                    .add("type", "ping")
                    .build()
                    .toString();

            session.getBasicRemote().sendText(pingMessage);
//            log.debug("已发送 ping 到: {}", currentKey);
            System.out.println("已发送 ping 到: "+currentKey);

        } catch (Exception e) {
            log.error("发送 ping 失败: {}", currentKey, e);
            closeConnection(CloseReason.CloseCodes.UNEXPECTED_CONDITION.getCode(), "Send ping error");
        }
    }

    @OnMessage
    public void onMessage(String message, Session session) {
        try {
            // 尝试解析 JSON
            JsonReader reader = Json.createReader(new StringReader(message));
            JsonObject json = reader.readObject();
            reader.close();

            String type = json.getString("type", "");

            if ("pong".equals(type)) {
                // 👇 收到前端回复的 pong，刷新时间
                this.lastPongTime = System.currentTimeMillis();
//                log.debug("收到 pong，刷新心跳: {}", currentKey);
                System.out.println("收到 pong，刷新心跳: "+currentKey);
                return;
            }

            // TODO: 处理其他业务消息（聊天、工单等）
            // 例如：handleBusinessMessage(json);

        } catch (Exception e) {
            log.error("解析 WebSocket 消息失败: {}", message, e);
        }
    }

    @OnClose
    public void onClose() {
        closeConnection(CloseReason.CloseCodes.NORMAL_CLOSURE.getCode(), "Client closed");
    }

    @OnError
    public void onError(Throwable error) {
        log.error("WebSocket 错误: {}", currentKey, error);
        closeConnection(CloseReason.CloseCodes.UNEXPECTED_CONDITION.getCode(), "Error: " + error.getMessage());
    }

    /**
     * 安全关闭连接并清理资源
     */
    private void closeConnection(int closeCode, String reason) {
        if (!closed.compareAndSet(false, true)) {
            return; // 已关闭
        }

        try {
            if (session != null && session.isOpen()) {
                session.close(new CloseReason(CloseReason.CloseCodes.getCloseCode(closeCode), reason));
            }
        } catch (IOException e) {
            log.warn("关闭 WebSocket 连接时出错: {}", currentKey, e);
        } finally {
            // 清理注册
            CopyOnWriteArraySet<HotelChatWebSocket> set = sessions.get(currentKey);
            if (set != null) {
                set.remove(this);
                if (set.isEmpty()) {
                    sessions.remove(currentKey);
                }
            }

            // 取消心跳任务
            if (pingFuture != null) {
                pingFuture.cancel(false);
            }
        }
    }

    // ===== 推送方法（保持不变）=====

    public static void pushToHotel(Long storeId, String messageJson) {
        sendMessage("hotel_" + storeId, messageJson);
    }

    public static void pushToGuest(String phone, String messageJson) {
        sendMessage("guest_" + phone, messageJson);
    }

    private static void sendMessage(String key, String messageJson) {
        CopyOnWriteArraySet<HotelChatWebSocket> set = sessions.get(key);
        if (set != null) {
            for (HotelChatWebSocket item : set) {
                try {
                    if (item.session != null && item.session.isOpen()) {
                        item.session.getBasicRemote().sendText(messageJson);
                    }
                } catch (IOException e) {
                    log.error("WebSocket 推送失败 to {}: {}", key, e.getMessage());
                }
            }
        }
    }
}