package com.nexloko.lkl.module.hotel.service.iot.config;

import com.nexloko.lkl.module.hotel.util.iot.IotMqttSecretKeyValidator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;

/**
 * MQTT 三元组 device_secret 加密主密钥启动强校验。
 *
 * <p>注意：开发、测试、生产环境都必须显式配置强随机密钥。</p>
 */
@Slf4j
@Component
public class IotMqttSecretKeyCheckRunner {

    @Value("${lkl.iot.mqtt.secret-key:}")
    private String mqttSecretKey;

    @PostConstruct
    public void checkSecretKey() {
        String checkedKey = IotMqttSecretKeyValidator.requireValid(mqttSecretKey);
        log.info("[IoT MQTT] {} 强校验通过，length={}",
                IotMqttSecretKeyValidator.PROPERTY_NAME, checkedKey.length());
    }
}
