package com.nexloko.lkl.module.hotel.service.alert;

import com.nexloko.lkl.module.hotel.enums.alert.AlertEventTypeEnum;

/**
 * 后台告警事件持久化的最终策略。
 *
 * “入住时段非客人开锁”不再生成 h_alert_event，也不会继续生成 h_notify_record。
 */
final class AlertEventPersistencePolicy {

    private static final String DISCARDED_EVENT_TYPE = AlertEventTypeEnum.STAY_NON_GUEST_UNLOCK.getCode();

    private AlertEventPersistencePolicy() {
    }

    static boolean shouldDiscard(String eventType) {
        return eventType != null && DISCARDED_EVENT_TYPE.equals(eventType.trim());
    }
}
