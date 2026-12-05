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

    /**
     * 调试台用于 commandId/logId 兜底关联的命令状态。
     *
     * <p>0=已创建、1=已下发等待结果、2=设备回读/ACK 已完成。
     * status=2 不能排除：回执匹配器会先把命令原子更新为 2，再由调试台查询上行事件；
     * 如果这里只认 0/1，就会出现“数据库已有 C3/02 且已匹配，但页面仍显示等待回复”的竞态窗口。</p>
     */
    static boolean isDebugRelatedCommandStatus(Integer status) {
        return status != null && (status == 0 || status == 1 || status == 2);
    }
}
