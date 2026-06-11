package com.nexloko.lkl.module.infra.framework.web.config;

import com.nexloko.lkl.framework.swagger.config.LklSwaggerAutoConfiguration;
import org.springdoc.core.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * infra 模块的 web 组件的 Configuration
 *
 * @author jack
 */
@Configuration(proxyBeanMethods = false)
public class InfraWebConfiguration {

    /**
     * infra 模块的 API 分组
     */
    @Bean
    public GroupedOpenApi infraGroupedOpenApi() {
        return LklSwaggerAutoConfiguration.buildGroupedOpenApiByPackage("infra",
                "com.nexloko.lkl.module.infra.controller");
    }

}
