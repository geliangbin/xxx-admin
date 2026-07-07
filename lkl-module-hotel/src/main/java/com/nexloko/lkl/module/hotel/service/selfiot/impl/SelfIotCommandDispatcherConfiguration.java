package com.nexloko.lkl.module.hotel.service.selfiot.impl;

import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotCommandDispatcher;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 自有 IoT 命令下发器配置。
 *
 * <p>修复点：</p>
 * <ul>
 *     <li>不要再让 NoopSelfIotCommandDispatcher、HttpSelfIotCommandDispatcher 通过 @Component 各自注册；</li>
 *     <li>统一在这里注册一个 SelfIotCommandDispatcher Bean；</li>
 *     <li>Bean 名固定包含 commandDispatcher，匹配 @Resource private SelfIotCommandDispatcher commandDispatcher；</li>
 *     <li>enabled=true 时使用 HTTP 真实下发；</li>
 *     <li>enabled=false 或未配置时使用 Noop，保证系统一定能启动。</li>
 * </ul>
 */
@Slf4j
@Configuration
public class SelfIotCommandDispatcherConfiguration {

    /**
     * 注册命令下发器。
     *
     * <p>注意：Bean 名必须包含 commandDispatcher，因为 @Resource 默认优先按字段名注入。</p>
     *
     * @param properties 自有网关下发配置
     * @return 命令下发器
     */
    @Bean(name = {"commandDispatcher", "selfIotCommandDispatcher"})
    public SelfIotCommandDispatcher commandDispatcher(SelfIotGatewayDispatchProperties properties) {
        boolean enabled = properties != null && Boolean.TRUE.equals(properties.getEnabled());

        if (enabled) {
            log.info("[SelfIotCommandDispatcherConfiguration][启用HTTP真实下发][baseUrl={}, commandPath={}]",
                    properties.getBaseUrl(), properties.getCommandPath());
            return new HttpSelfIotCommandDispatcher(properties);
        }

        log.info("[SelfIotCommandDispatcherConfiguration][启用Noop下发][仅落库不真实下发]");
        return new NoopSelfIotCommandDispatcher();
    }

}
