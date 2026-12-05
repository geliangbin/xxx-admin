package com.nexloko.lkl.module.hotel.service.selfiot.impl;

import com.nexloko.lkl.framework.iot.core.LklMqttTemplate;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotCommandDispatcher;
import com.nexloko.lkl.module.hotel.service.iot.status.GatewayOnlineGuardService;
import com.nexloko.lkl.module.hotel.service.iot.gatewaylog.GatewayLogCaptureService;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.SelfGatewayExchangeAuditService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 自有 IoT 命令下发器配置。
 *
 * <p>统一在这里注册一个 SelfIotCommandDispatcher Bean，避免多个实现类同时被 @Resource 注入冲突。</p>
 */
@Slf4j
@Configuration
public class SelfIotCommandDispatcherConfiguration {

    /**
     * 注册命令下发器。
     *
     * <p>Bean 名必须包含 commandDispatcher，因为 @Resource 默认优先按字段名注入。</p>
     */
    @Bean(name = {"commandDispatcher", "selfIotCommandDispatcher"})
    public SelfIotCommandDispatcher commandDispatcher(SelfIotGatewayDispatchProperties properties,
                                                      ObjectProvider<LklMqttTemplate> mqttTemplateProvider,
                                                      GatewayOnlineGuardService gatewayOnlineGuardService,
                                                      GatewayLogCaptureService gatewayLogCaptureService,
                                                      SelfGatewayExchangeAuditService exchangeAuditService) {
        boolean enabled = properties != null && Boolean.TRUE.equals(properties.getEnabled());
        if (!enabled) {
            log.info("[SelfIotCommandDispatcherConfiguration][启用Noop下发][enabled=false，仅落库不真实下发]");
            return new NoopSelfIotCommandDispatcher();
        }

        String channel = properties.getChannel() == null ? "http" : properties.getChannel().trim().toLowerCase();
        if ("mqtt".equals(channel)) {
            LklMqttTemplate mqttTemplate = mqttTemplateProvider.getIfAvailable();
            if (mqttTemplate == null) {
                log.error("[SelfIotCommandDispatcherConfiguration][MQTT下发不可用][未找到LklMqttTemplate，降级Noop]");
                return new NoopSelfIotCommandDispatcher();
            }
            log.info("[SelfIotCommandDispatcherConfiguration][启用MQTT真实下发][productKey={}, qos={}, publishTimeoutMillis={}]",
                    properties.getProductKey(), properties.getMqttQos(), properties.getMqttPublishTimeoutMillis());
            return new MqttSelfIotCommandDispatcher(properties, mqttTemplate, gatewayOnlineGuardService,
                    gatewayLogCaptureService, exchangeAuditService);
        }

        log.info("[SelfIotCommandDispatcherConfiguration][启用HTTP真实下发][baseUrl={}, commandPath={}]",
                properties.getBaseUrl(), properties.getCommandPath());
        return new HttpSelfIotCommandDispatcher(properties);
    }
}
