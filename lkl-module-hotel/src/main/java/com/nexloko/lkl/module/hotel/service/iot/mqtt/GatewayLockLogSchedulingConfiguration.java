package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

/** 保留配置入口；@Scheduled 统一由 LklSchedulingAutoConfiguration 控制。 */
@Configuration
@ConditionalOnProperty(prefix = "lkl.scheduling", name = "enabled", havingValue = "true")
public class GatewayLockLogSchedulingConfiguration {
}
