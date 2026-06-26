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

    /** 开放平台 BASEURL，例如：https://hotel.beancomm.net/hapi/open */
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
     * 门锁透传开门指令 HEX。
     * <p>
     * 用于 /room/control action=passthrough 的 payload.data。
     * 翼数文档要求：HEX 格式，buffer 最大长度 12 字节，即最多 24 个十六进制字符。
     * </p>
     */
    private String doorLockOpenPayload;

    /**
     * 门锁透传关门指令 HEX。
     * <p>
     * 用于 /room/control action=passthrough 的 payload.data。
     * 翼数文档要求：HEX 格式，buffer 最大长度 12 字节，即最多 24 个十六进制字符。
     * </p>
     */
    private String doorLockClosePayload;
}

