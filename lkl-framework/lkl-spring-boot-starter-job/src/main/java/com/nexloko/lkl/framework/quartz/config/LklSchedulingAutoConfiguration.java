package com.nexloko.lkl.framework.quartz.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 统一控制所有 Spring @Scheduled；dev 不注册定时调度后处理器。 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "lkl.scheduling", name = "enabled", havingValue = "true")
@EnableScheduling
public class LklSchedulingAutoConfiguration {
}
