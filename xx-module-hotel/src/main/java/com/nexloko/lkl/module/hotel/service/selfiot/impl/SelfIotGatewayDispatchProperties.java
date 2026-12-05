package com.nexloko.lkl.module.hotel.service.selfiot.impl;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 自有蓝牙网关控制服务配置。
 *
 * <p>配置示例：</p>
 * <pre>
 * hotel:
 *   self-iot:
 *     gateway-dispatch:
 *       enabled: true
 *       base-url: http://gateway.example.com:8080/openapi
 *       command-path: /gateway/command/send
 *       read-timeout-millis: 10000
 *       log-body: true
 * </pre>
 */
@Data
@Component
@ConfigurationProperties(prefix = "hotel.self-iot.gateway-dispatch")
public class SelfIotGatewayDispatchProperties {

    /**
     * 是否启用真实 HTTP 下发。
     *
     * <p>true：走 HttpSelfIotCommandDispatcher，真实请求内部蓝牙网关控制服务。</p>
     * <p>false：走 NoopSelfIotCommandDispatcher，只落库，不真实下发。</p>
     */
    private Boolean enabled = false;

    /**
     * 下发通道：http / mqtt。
     *
     * <p>http：调用内部蓝牙网关控制服务。</p>
     * <p>mqtt：直接发布到 sys/{productKey}/{gatewayMac}/thing/service。</p>
     */
    private String channel = "http";

    /**
     * MQTT 下发时使用的产品 Key。
     */
    private String productKey = "GATEWAY_BASIC";

    /**
     * MQTT 下发 QoS。
     */
    private Integer mqttQos = 1;

    /**
     * MQTT 下发等待发布完成超时时间。
     */
    private Integer mqttPublishTimeoutMillis = 10000;

    /**
     * 内部蓝牙网关控制服务地址。
     *
     * <p>示例：http://gateway.example.com:8080/openapi</p>
     */
    private String baseUrl;

    /**
     * 命令下发接口路径。
     *
     * <p>最终请求地址 = baseUrl + commandPath。</p>
     */
    private String commandPath = "/gateway/command/send";

    /**
     * 连接超时，毫秒。
     */
    private Integer connectTimeoutMillis = 3000;

    /**
     * 读取超时，毫秒。
     */
    private Integer readTimeoutMillis = 10000;

    /**
     * 是否打印请求体。
     *
     * <p>测试环境建议 true，生产环境建议 false。</p>
     */
    private Boolean logBody = true;

}
