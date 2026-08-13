package com.nexloko.lkl.module.openapi.framework.permission.annotation;

import java.lang.annotation.*;

/**
 * 第三方API接口权限级别注解
 *
 * @author 耐克斯
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface ApiLevel {

    /**
     * 权限级别（basic/premium/all）
     */
    String value();

}