package com.nexloko.lkl.framework.iot.mqtt5.config;

import com.hivemq.client.mqtt.mqtt5.Mqtt5AsyncClient;
import com.nexloko.lkl.framework.iot.core.LklMqttConnectionListener;
import com.nexloko.lkl.framework.iot.core.LklMqttMessageDispatcher;
import com.nexloko.lkl.framework.iot.core.LklMqttMessageHandler;
import com.nexloko.lkl.framework.iot.core.LklMqttTemplate;
import com.nexloko.lkl.framework.iot.mqtt5.core.LklMqtt5ClientFactory;
import com.nexloko.lkl.framework.iot.mqtt5.core.LklMqtt5ConnectionState;
import com.nexloko.lkl.framework.iot.mqtt5.core.LklMqtt5LifecycleManager;
import com.nexloko.lkl.framework.iot.mqtt5.core.LklMqtt5Template;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * MQTT 5.0 自动配置。
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(LklMqtt5Properties.class)
@ConditionalOnClass(Mqtt5AsyncClient.class)
@ConditionalOnProperty(prefix = "lkl.iot.mqtt5", name = "enabled", havingValue = "true")
public class LklMqtt5AutoConfiguration {

    @Bean
    public AtomicBoolean lklMqtt5ConnectedFlag() {
        return new AtomicBoolean(false);
    }

    @Bean
    public LklMqtt5ConnectionState lklMqtt5ConnectionState(LklMqtt5Properties properties,
                                                           AtomicBoolean lklMqtt5ConnectedFlag) {
        return new LklMqtt5ConnectionState(properties, lklMqtt5ConnectedFlag);
    }

    @Bean
    @ConditionalOnMissingBean
    public LklMqtt5ClientFactory lklMqtt5ClientFactory() {
        return new LklMqtt5ClientFactory();
    }

    @Bean
    public Mqtt5AsyncClient lklMqtt5AsyncClient(LklMqtt5ClientFactory factory,
                                                LklMqtt5Properties properties,
                                                AtomicBoolean lklMqtt5ConnectedFlag,
                                                LklMqtt5ConnectionState connectionState,
                                                List<LklMqttConnectionListener> listeners) {
        return factory.create(properties, lklMqtt5ConnectedFlag, connectionState,
                listeners == null ? Collections.emptyList() : listeners);
    }

    @Bean
    @ConditionalOnMissingBean
    public LklMqttMessageDispatcher lklMqttMessageDispatcher(List<LklMqttMessageHandler> handlers) {
        return new LklMqttMessageDispatcher(handlers);
    }

    @Bean
    public LklMqtt5Template lklMqtt5Template(Mqtt5AsyncClient client, AtomicBoolean lklMqtt5ConnectedFlag,
                                             LklMqtt5ConnectionState connectionState) {
        return new LklMqtt5Template(client, lklMqtt5ConnectedFlag, connectionState);
    }

    @Bean
    @ConditionalOnMissingBean(LklMqttTemplate.class)
    public LklMqttTemplate lklMqttTemplate(LklMqtt5Template template) {
        return template;
    }

    @Bean
    public LklMqtt5LifecycleManager lklMqtt5LifecycleManager(Mqtt5AsyncClient client,
                                                              LklMqtt5Properties properties,
                                                              LklMqttTemplate template,
                                                              LklMqttMessageDispatcher dispatcher,
                                                              LklMqtt5ConnectionState connectionState,
                                                              List<LklMqttConnectionListener> listeners) {
        return new LklMqtt5LifecycleManager(client, properties, template, dispatcher, connectionState,
                listeners == null ? Collections.emptyList() : listeners);
    }
}
