package com.nexloko.lkl.module.hotel.service.selfiot.impl;

/**
 * MQTT 调试台上行来源判定策略。
 *
 * <p>主动上报不能仅因为 logId 曾经和任意历史 commandId 相同就被永久判成“命令回复”。
 * transportCommandMatched 只允许代表“当前仍在等待结果的命令”传输层匹配。</p>
 */
final class MqttDebugEventSourcePolicy {

    private MqttDebugEventSourcePolicy() {
    }

    static boolean isCommandResponse(Boolean commandAckMatched,
                                     String matchedCommandNo,
                                     boolean transportCommandMatched) {
        return Boolean.TRUE.equals(commandAckMatched)
                || (matchedCommandNo != null && !matchedCommandNo.trim().isEmpty())
                || transportCommandMatched;
    }
}
