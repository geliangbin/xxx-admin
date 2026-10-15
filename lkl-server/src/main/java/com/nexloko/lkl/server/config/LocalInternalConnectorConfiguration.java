package com.nexloko.lkl.server.config;

import lombok.extern.slf4j.Slf4j;
import org.apache.catalina.connector.Connector;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.embedded.tomcat.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** dev/test/prod 共用的本机内部桥接入口；主服务已占用该端口时不再重复创建 Connector。 */
@Slf4j
@Configuration
public class LocalInternalConnectorConfiguration {

    @Bean
    public WebServerFactoryCustomizer<TomcatServletWebServerFactory> localOnlyBridgeConnector(
            @Value("${lkl.internal.loopback-port:48080}") int loopbackPort,
            @Value("${server.port:48080}") int serverPort) {
        return factory -> {
            // 当前三套环境的主服务端口也是 48080，重复绑定会导致启动时端口冲突。
            // Controller 逐个接口校验连接的真实远端地址为 127.0.0.1。
            if (loopbackPort == serverPort) {
                log.info("【本机桥接】使用现有主端口 127.0.0.1:{}，不重复创建 Connector", loopbackPort);
                return;
            }
            Connector connector = new Connector("org.apache.coyote.http11.Http11NioProtocol");
            connector.setPort(loopbackPort);
            connector.setProperty("address", "127.0.0.1");
            connector.setScheme("http");
            connector.setSecure(false);
            factory.addAdditionalTomcatConnectors(connector);
            log.info("【本机桥接】额外回环监听入口 127.0.0.1:{} 已配置（不可映射到公网）", loopbackPort);
        };
    }
}
