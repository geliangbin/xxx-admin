package com.nexloko.lkl.module.hotel.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.server.standard.ServerEndpointExporter;

/**
 * 酒店聊天 WebSocket 配置。
 *
 * 重要说明：
 * 1. HotelChatWebSocket 使用的是 javax.websocket 的 @ServerEndpoint。
 * 2. Spring Boot 内嵌 Tomcat 运行时，必须注册 ServerEndpointExporter，
 *    否则 @ServerEndpoint("/ws/chat/...") 不会被扫描注册。
 * 3. 如果项目将来打成 WAR 部署到外部 Tomcat，可以移除该 Bean。
 */
@Configuration
public class HotelWebSocketConfig {

    @Bean
    @ConditionalOnMissingBean(ServerEndpointExporter.class)
    public ServerEndpointExporter serverEndpointExporter() {
        return new ServerEndpointExporter();
    }
}
