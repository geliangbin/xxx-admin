package com.nexloko.lkl.module.hotel.service.alert;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import com.nexloko.lkl.module.hotel.service.log.LockPhysicalRecordParser;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 当前住客开锁证据归一化工具。
 *
 * <p>B1 0x15（小程序/蓝牙开锁）在不同门锁固件中存在两种真实上报格式：</p>
 * <ol>
 *     <li>协议标准格式：B1 内容 4B 的末 3B 携带 A4 指令序号；</li>
 *     <li>现场兼容格式：B1 内容为 00000000，但 B1 当前日志序号与 A4 指令序号相同。</li>
 * </ol>
 *
 * <p>因此告警识别必须同时使用两个候选来源，并排除全 0 / 全 F 占位值。只读内容字段会把
 * 正常住客开锁误判为“没有关联 A4”。</p>
 */
final class GuestUnlockEvidence {

    private static final int MESSAGE_ID_HEX_LENGTH = 6;

    private GuestUnlockEvidence() {
    }

    static Set<String> resolveRelatedA4MessageIds(LogDO logDO,
                                                   LockPhysicalRecordParser.ParseResult physicalRecord) {
        if (logDO == null && physicalRecord == null) {
            return Collections.emptySet();
        }
        Set<String> result = new LinkedHashSet<String>();

        // 标准固件：0x15 的 content 4B 中携带蓝牙 A4 指令序号（通常为 00 + 3B 序号）。
        if (physicalRecord != null) {
            addUsableMessageId(result, physicalRecord.getCredentialContent());
        }

        // 现场固件兼容：content=00000000，但 B1 自身 messageId 与刚执行的 A4 序号一致。
        if (logDO != null) {
            addUsableMessageId(result, logDO.getMessageId());
        }
        return result.isEmpty() ? Collections.<String>emptySet() : result;
    }

    static String normalizeMessageId(String value) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        String hex = value.replace("0x", "")
                .replace("0X", "")
                .replaceAll("[^0-9A-Fa-f]", "")
                .toUpperCase(Locale.ROOT);
        if (hex.length() > MESSAGE_ID_HEX_LENGTH) {
            hex = hex.substring(hex.length() - MESSAGE_ID_HEX_LENGTH);
        }
        while (hex.length() < MESSAGE_ID_HEX_LENGTH) {
            hex = "0" + hex;
        }
        return hex;
    }

    static boolean containsMessageId(Set<String> candidates, String value) {
        if (candidates == null || candidates.isEmpty()) {
            return false;
        }
        String normalized = normalizeMessageId(value);
        return isUsableMessageId(normalized) && candidates.contains(normalized);
    }

    static String normalizePhone(String value) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        String digits = value.replaceAll("[^0-9]", "");
        if (digits.startsWith("0086") && digits.length() > 11) {
            digits = digits.substring(4);
        } else if (digits.startsWith("86") && digits.length() > 11) {
            digits = digits.substring(2);
        }
        return StrUtil.isBlank(digits) ? null : digits;
    }

    static boolean samePhone(String left, String right) {
        String normalizedLeft = normalizePhone(left);
        String normalizedRight = normalizePhone(right);
        return StrUtil.isNotBlank(normalizedLeft) && normalizedLeft.equals(normalizedRight);
    }

    private static void addUsableMessageId(Set<String> result, String value) {
        String normalized = normalizeMessageId(value);
        if (isUsableMessageId(normalized)) {
            result.add(normalized);
        }
    }

    private static boolean isUsableMessageId(String value) {
        if (StrUtil.isBlank(value)) {
            return false;
        }
        // 000000 / FFFFFF 都是协议占位值，不能参与 A4 关联，否则会发生错误放行。
        return !value.matches("0+") && !value.matches("F+");
    }
}
