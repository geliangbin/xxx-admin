package com.nexloko.lkl.module.hotel.service.writecard.pc;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import java.util.Locale;

/** Validation for the PC-only room-card entry. No changes to shared lock codecs. */
public final class PcRoomCardPolicy {
    private PcRoomCardPolicy() { }

    public static void requireMode(String mode) {
        if (!"03".equals(mode) && !"04".equals(mode)) {
            throw invalid("PC单房卡仅允许普通或应急单房权限");
        }
    }

    public static String hex(String value, int size, String name) {
        String normalized = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        if (!normalized.matches("[0-9A-F]{" + size + "}")) {
            throw invalid(name + "格式错误，已停止PC制卡");
        }
        return normalized;
    }

    public static String mac(String value) {
        String normalized = value == null ? "" : value.trim().replace(":", "").replace("-", "");
        normalized = hex(normalized, 12, "门锁MAC");
        if ("000000000000".equals(normalized) || "FFFFFFFFFFFF".equals(normalized)) {
            throw invalid("门锁MAC不能为零值或广播值");
        }
        return normalized;
    }

    public static ServiceException invalid(String message) {
        return new ServiceException(400, message);
    }
}
