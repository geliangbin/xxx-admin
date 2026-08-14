package com.nexloko.lkl.module.openapi.framework.signature.config;

import com.nexloko.lkl.module.openapi.framework.signature.aop.OpenApiSignatureAspect;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 第三方API签名验证自动配置类
 *
 * @author 耐克斯
 */
@Configuration
public class OpenApiSignatureAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public OpenApiSignatureAspect openApiSignatureAspect() {
        return new OpenApiSignatureAspect();
    }

}