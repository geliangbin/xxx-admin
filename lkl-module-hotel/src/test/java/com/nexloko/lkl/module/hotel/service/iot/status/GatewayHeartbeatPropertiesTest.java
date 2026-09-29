package com.nexloko.lkl.module.hotel.service.iot.status;

import java.time.LocalDateTime;

/** 网关心跳参数计算回归测试；不依赖 Spring 容器，方便在 IDE 中直接运行。 */
public final class GatewayHeartbeatPropertiesTest {
    private static int count;
    private static void check(boolean value, String message) {
        count++;
        if (!value) throw new AssertionError("case " + count + ": " + message);
    }
    public static void main(String[] args) {
        GatewayHeartbeatProperties properties = new GatewayHeartbeatProperties();
        properties.setIntervalSeconds(30);
        properties.setMissThreshold(3);
        check(properties.timeoutSeconds() == 90L, "测试环境30秒心跳连续3周期超时应为90秒");
        LocalDateTime base = LocalDateTime.of(2026, 9, 28, 14, 0, 0);
        check(base.plusSeconds(90).equals(properties.deadlineFrom(base)), "deadline计算应使用 interval * missThreshold");
        properties.setIntervalSeconds(300);
        properties.setMissThreshold(3);
        check(properties.timeoutSeconds() == 900L, "生产5分钟心跳连续3周期超时应为15分钟");
        properties.setAckQos(1);
        check(properties.effectiveAckQos() == 1, "心跳ACK默认使用QoS1");
        check("nexloko".equals(properties.getAckPayload()), "固定ACK应为nexloko");
        check("hotel:self-iot:heartbeat:lease:".equals(properties.effectiveLeaseKeyPrefix()), "Redis租约前缀默认值应稳定");
        System.out.println("PASS " + count + " gateway heartbeat property checks");
    }
}
