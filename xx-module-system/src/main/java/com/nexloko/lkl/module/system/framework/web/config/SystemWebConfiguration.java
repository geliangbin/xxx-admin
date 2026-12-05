package com.nexloko.lkl.module.system.framework.web.config;

import com.nexloko.lkl.framework.swagger.config.LklSwaggerAutoConfiguration;
import org.springdoc.core.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * system 模块的 web 组件的 Configuration
 *
 * @author jack
 */
@Configuration(proxyBeanMethods = false)
public class SystemWebConfiguration {

    /**
     * system 模块的 API 分组
     */
    @Bean
    public GroupedOpenApi systemGroupedOpenApi() {
        return LklSwaggerAutoConfiguration.buildGroupedOpenApiByPackage("system",
                "com.nexloko.lkl.module.system.controller");
    }

}
