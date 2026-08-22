package com.nexloko.lkl.module.hotel.service.alert;

import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertEventDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.NotifyRecordDO;
import com.nexloko.lkl.module.hotel.enums.alert.AlertEventTypeEnum;

/**
 * 微信服务号告警的最终发送策略。
 *
 * 正常检测入口会在事件落库前丢弃“入住时段非客人开锁”；本策略负责处理历史数据、
 * 模拟/直接调用以及未来可能新增的发送入口，保证微信服务号仍然不会推送。
 */
final class WechatAlertNotificationPolicy {

    static final String HARD_BLOCK_REASON = "业务硬屏蔽：入住时段非客人开锁不发送微信服务号通知";

    private static final String BLOCKED_EVENT_CODE = AlertEventTypeEnum.STAY_NON_GUEST_UNLOCK.getCode();
    private static final String BLOCKED_EVENT_NAME = "入住时段非客人开锁";

    private WechatAlertNotificationPolicy() {
    }

    static boolean isHardBlocked(AlertEventDO eventDO, NotifyRecordDO recordDO) {
        if (eventDO != null && eventDO.getEventType() != null && !eventDO.getEventType().trim().isEmpty()) {
            // 事件类型完整时只按精确 code 判断，绝不误伤其他告警类型。
            return BLOCKED_EVENT_CODE.equals(eventDO.getEventType().trim());
        }

        // 兼容事件已被删除但旧失败通知记录仍在队列中的情况。
        // 历史 templateData 中会保留“事件类型=入住时段非客人开锁”。
        return containsBlockedMarker(eventDO == null ? null : eventDO.getEventTitle())
                || containsBlockedMarker(eventDO == null ? null : eventDO.getEventContent())
                || containsBlockedMarker(recordDO == null ? null : recordDO.getTemplateData());
    }

    private static boolean containsBlockedMarker(String text) {
        return text != null && (text.contains(BLOCKED_EVENT_CODE) || text.contains(BLOCKED_EVENT_NAME));
    }
}
