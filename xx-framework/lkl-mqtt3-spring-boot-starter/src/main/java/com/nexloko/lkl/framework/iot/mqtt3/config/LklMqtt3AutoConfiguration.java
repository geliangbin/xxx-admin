package com.nexloko.lkl.framework.iot.mqtt3.config;

import com.hivemq.client.mqtt.mqtt3.Mqtt3AsyncClient;
import com.nexloko.lkl.framework.iot.core.LklMqttConnectionListener;
import com.nexloko.lkl.framework.iot.core.LklMqttMessageDispatcher;
import com.nexloko.lkl.framework.iot.core.LklMqttMessageHandler;
import com.nexloko.lkl.framework.iot.core.LklMqttTemplate;
import com.nexloko.lkl.framework.iot.mqtt3.core.LklMqtt3ClientFactory;
import com.nexloko.lkl.framework.iot.mqtt3.core.LklMqtt3LifecycleManager;
import com.nexloko.lkl.framework.iot.mqtt3.core.LklMqtt3Template;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * MQTT 3.1.1 自动配置。
 */
@EnableConfigurationProperties(LklMqtt3Properties.class)
@ConditionalOnClass(Mqtt3AsyncClient.class)
@ConditionalOnProperty(prefix = "lkl.iot.mqtt3", name = "enabled", havingValue = "true")
public class LklMqtt3AutoConfiguration {

    @Bean
    public AtomicBoolean lklMqtt3ConnectedFlag() {
        return new AtomicBoolean(false);
    }

    @Bean
    @ConditionalOnMissingBean
    public LklMqtt3ClientFactory lklMqtt3ClientFactory() {
        return new LklMqtt3ClientFactory();
    }

    @Bean
    public Mqtt3AsyncClient lklMqtt3AsyncClient(LklMqtt3ClientFactory factory,
                                                LklMqtt3Properties properties,
                                                AtomicBoolean lklMqtt3ConnectedFlag,
                                                List<LklMqttConnectionListener> listeners) {
        return factory.create(properties, lklMqtt3ConnectedFlag,
                listeners == null ? Collections.emptyList() : listeners);
    }

    @Bean
    @ConditionalOnMissingBean
    public LklMqttMessageDispatcher lklMqttMessageDispatcher(List<LklMqttMessageHandler> handlers) {
        return new LklMqttMessageDispatcher(handlers);
    }

    @Bean
    public LklMqtt3Template lklMqtt3Template(Mqtt3AsyncClient client, AtomicBoolean lklMqtt3ConnectedFlag) {
        return new LklMqtt3Template(client, lklMqtt3ConnectedFlag);
    }

    @Bean
    @ConditionalOnMissingBean(LklMqttTemplate.class)
    public LklMqttTemplate lklMqttTemplate(LklMqtt3Template template) {
        return template;
    }

    @Bean
    public LklMqtt3LifecycleManager lklMqtt3LifecycleManager(Mqtt3AsyncClient client,
                                                              LklMqtt3Properties properties,
                                                              LklMqttTemplate template,
                                                              LklMqttMessageDispatcher dispatcher,
                                                              List<LklMqttConnectionListener> listeners) {
        return new LklMqtt3LifecycleManager(client, properties, template, dispatcher,
                listeners == null ? Collections.emptyList() : listeners);
    }
}
