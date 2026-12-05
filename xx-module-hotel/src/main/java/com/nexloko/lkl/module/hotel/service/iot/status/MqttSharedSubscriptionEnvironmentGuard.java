package com.nexloko.lkl.module.hotel.service.iot.status;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * MQTT5 共享订阅环境隔离保护。
 *
 * <p>如果 dev/test 使用相同 $share/{group}/sys/+/+/thing/event，EMQX 会把消息在消费者之间负载均衡，
 * 典型现象就是设备每5分钟都 publish，但某一个后台/数据库只看到 07、09、0B，页面表现成10分钟一条。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MqttSharedSubscriptionEnvironmentGuard implements ApplicationRunner {

    private static final Pattern SHARED_EVENT = Pattern.compile(
            "^\\$share/([^/]+)/sys/\\+/\\+/thing/event(?:/#)?$");

    private final Environment environment;
    private final GatewayHeartbeatProperties heartbeatProperties;

    @Override
    public void run(ApplicationArguments args) {
        String expected = trim(heartbeatProperties.getExpectedSharedGroup());
        if (expected == null || !Boolean.TRUE.equals(heartbeatProperties.getEnabled())) {
            return;
        }

        String eventSubscription = findConfiguredEventSubscription();
        String actual = extractSharedGroup(eventSubscription);
        String profiles = Arrays.toString(environment.getActiveProfiles());

        if (actual == null) {
            handleMismatch("未找到有效的 MQTT5 thing/event shared subscription，expectedGroup="
                    + expected + ", activeProfiles=" + profiles + ", configured=" + eventSubscription);
            return;
        }

        if (!expected.equals(actual)) {
            handleMismatch("MQTT5 shared group 与当前环境不一致：expected=" + expected
                    + ", actual=" + actual + ", activeProfiles=" + profiles
                    + ", topicFilter=" + eventSubscription
                    + "。dev/test 共组会导致上行消息被Broker分流，单个后台看起来像隔一次丢一次心跳");
            return;
        }

        log.info("[MQTT共享订阅环境校验][通过] activeProfiles={}, group={}, topicFilter={}",
                profiles, actual, eventSubscription);
    }

    private String findConfiguredEventSubscription() {
        for (int i = 0; i < 16; i++) {
            String value = environment.getProperty("lkl.iot.mqtt5.subscriptions[" + i + "].topic-filter");
            if (value != null && value.contains("/thing/event")) {
                return value.trim();
            }
        }
        return null;
    }

    static String extractSharedGroup(String topicFilter) {
        if (topicFilter == null) return null;
        Matcher matcher = SHARED_EVENT.matcher(topicFilter.trim());
        return matcher.matches() ? matcher.group(1) : null;
    }

    private void handleMismatch(String message) {
        if (Boolean.TRUE.equals(heartbeatProperties.getFailOnSharedGroupMismatch())) {
            throw exception(HOTEL_MQTT_SHARED_SUBSCRIPTION_ENVIRONMENT_GUARD_241, message);
        }
        log.error("[MQTT共享订阅环境校验][失败] {}", message);
    }

    private static String trim(String value) {
        if (value == null || value.trim().isEmpty()) return null;
        return value.trim();
    }
}
