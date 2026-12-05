package com.nexloko.lkl.module.hotel.framework.web.config;

import com.nexloko.lkl.framework.swagger.config.LklSwaggerAutoConfiguration;
import org.springdoc.core.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * hotel 模块的 web 组件的 Configuration。
 *
 * <p>主要用于注册 Swagger / Knife4j 的 hotel 分组，让接口文档下拉框可以展示 hotel 模块。</p>
 */
@Configuration(proxyBeanMethods = false)
public class HotelWebConfiguration {

    /**
     * hotel 模块的 API 分组。
     *
     * <p>这里按 hotel 模块的 controller 包进行分组，不再单纯依赖 URL 前缀。
     * 因此 /hotel/**、/h/**、/lock/**、/internal/** 等 hotel 模块接口都会进入 hotel 分组，
     * 但 system、infra 等其它模块不会混进来。</p>
     */
    @Bean
    public GroupedOpenApi hotelGroupedOpenApi() {
        return LklSwaggerAutoConfiguration.buildGroupedOpenApiByPackage("hotel",
                "com.nexloko.lkl.module.hotel.controller");
    }

}
