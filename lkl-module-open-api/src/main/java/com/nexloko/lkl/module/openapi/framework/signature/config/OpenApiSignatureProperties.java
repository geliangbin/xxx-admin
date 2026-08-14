package com.nexloko.lkl.module.openapi.framework.signature.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * 第三方API签名配置属性
 *
 * @author 耐克斯
 */
@ConfigurationProperties(prefix = "lkl.openapi.signature")
@Data
@Validated
public class OpenApiSignatureProperties {

    /**
     * 签名超时时间（毫秒），默认10分钟
     */
    private Long timeout = 600000L;

    /**
     * Nonce缓存过期时间（秒），默认15分钟
     */
    private Integer nonceExpireSeconds = 900;

}