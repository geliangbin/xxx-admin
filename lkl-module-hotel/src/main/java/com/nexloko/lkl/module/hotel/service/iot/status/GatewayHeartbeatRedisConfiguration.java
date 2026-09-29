package com.nexloko.lkl.module.hotel.service.iot.status;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.PatternTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

/** Redis key-expired 事件容器。 */
@Slf4j
@Configuration(proxyBeanMethods = false)
public class GatewayHeartbeatRedisConfiguration {

    @Bean(initMethod = "start", destroyMethod = "stop")
    public RedisMessageListenerContainer gatewayHeartbeatRedisMessageListenerContainer(
            RedisConnectionFactory connectionFactory,
            GatewayHeartbeatTimeoutListener listener) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        // 监听所有 DB，兼容 dev/test/prod Redis database 配置不同。
        container.addMessageListener(listener, new PatternTopic("__keyevent@*__:expired"));
        log.info("[网关心跳租约] 已注册 Redis expired 监听；Redis 需开启 notify-keyspace-events Ex");
        return container;
    }
}
