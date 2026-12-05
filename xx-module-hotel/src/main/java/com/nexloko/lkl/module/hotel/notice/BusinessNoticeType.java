package com.nexloko.lkl.module.hotel.notice;

public enum BusinessNoticeType {
    GUEST_REQUEST("客需通知"),
    ROOM_EXTENSION("续房通知"),
    GUEST_REVIEW("用户评价通知"),
    SERVICE_WORK_ORDER("服务工单通知");

    private final String label;

    BusinessNoticeType(String label) {
        this.label = label;
    }

    String label() {
        return label;
    }
}
