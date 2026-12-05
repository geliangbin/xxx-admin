package com.nexloko.lkl.module.openapi.framework.signature.annotation;

import java.lang.annotation.*;

/**
 * 第三方API签名验证注解（独立于现有@ApiSignature）
 *
 * @author 耐克斯
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface OpenApiSignature {

    /**
     * 是否启用签名验证（默认启用）
     */
    boolean enabled() default true;

    /**
     * 签名超时时间（毫秒），默认10分钟
     */
    long timeout() default 600000;

}