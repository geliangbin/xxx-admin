package com.nexloko.lkl.module.hotel.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 翼数 / Beancomm 酒店开放平台配置。
 *
 */
@Data
@Component
@ConfigurationProperties(prefix = "hotel.beancomm.open")
public class BeancommOpenProperties {

    /** 是否启用翼数开放平台对接 */
    private Boolean enabled = true;

    /** 开放平台 BASEURL，例如：https://provider.example.com/hapi/open */
    private String baseUrl;

    /** 对方分配的 AppId */
    private String appId;

    /** 对方分配的 AppSecret */
    private String secret;

    /** 连接超时，毫秒 */
    private Integer connectTimeoutMillis = 5000;

    /** 读取超时，毫秒 */
    private Integer readTimeoutMillis = 10000;

    /** 是否打印请求体日志，生产环境建议 false */
    private Boolean logBody = false;

    /**
     * 是否校验翼数 callback 通知签名。
     *
     * <p>测试联调阶段如果翼数暂时没有带签名头，可以临时配置 false；生产环境建议保持 true。</p>
     */
    private Boolean callbackVerifySignature = true;

    /**
     * callback 通知时间戳允许误差，单位秒。
     *
     * <p>翼数文档要求误差不超过 10 分钟，默认 600 秒。</p>
     */
    private Integer callbackTimestampToleranceSeconds = 600;

    /**
     * 兼容旧配置：门锁透传开门指令 HEX。
     * <p>
     * 当前业务默认不再从配置读取，后端每次动态生成 10B A4 普通/应急开门指令。
     * </p>
     */
    @Deprecated
    private String doorLockOpenPayload;

    /**
     * 兼容旧配置：门锁透传关门指令 HEX。
     * <p>
     * 当前透传关门已隐藏且不再下发，该字段仅保留兼容历史配置。
     * </p>
     */
    @Deprecated
    private String doorLockClosePayload;
}

