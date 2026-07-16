package com.nexloko.lkl.module.hotel.service.log;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.Locale;

/**
 * B1/B5 门锁物理记录严格解析器。
 *
 * <p>飞房、非入住外开、入住期非客人开锁属于高敏感告警，核心判断必须只使用
 * 协议原始字段，禁止根据描述文字里的“外开、成功、小程序”等关键词猜测。</p>
 */
public final class LockPhysicalRecordParser {

    private static final int FULL_PACKET_MIN_HEX_LENGTH = 40;
    private static final int COMPACT_B5_MIN_HEX_LENGTH = 24;

    private LockPhysicalRecordParser() {
    }

    public static ParseResult parse(LogDO logDO) {
        if (logDO == null) {
            return ParseResult.invalid("日志为空");
        }
        String cmd = normalizeCommand(logDO.getCmd());
        if (!"B1".equals(cmd) && !"B5".equals(cmd)) {
            return ParseResult.invalid("不是B1/B5物理记录");
        }

        // 只从 contentStr 读取完整原始包。content 是协议里的 4B 内容字段，description 是展示文本，均不能当原始包。
        String raw = normalizeHex(logDO.getContentStr());
        if (StrUtil.isBlank(raw) || !raw.startsWith(cmd) || (raw.length() & 1) == 1) {
            return ParseResult.invalid("原始HEX为空、指令头不一致或长度不是偶数");
        }

        if (raw.length() >= FULL_PACKET_MIN_HEX_LENGTH) {
            return ParseResult.valid(cmd, raw,
                    substring(raw, 16, 18),
                    substring(raw, 28, 30),
                    substring(raw, 30, raw.length() - 2),
                    substring(raw, raw.length() - 2, raw.length()),
                    false);
        }

        // 紧凑格式只允许 B5。B1 的标准字段位置固定，长度不足必须判无效，不能按 B5 位置误切。
        if ("B5".equals(cmd) && raw.length() >= COMPACT_B5_MIN_HEX_LENGTH) {
            return ParseResult.valid(cmd, raw,
                    substring(raw, 10, 12),
                    substring(raw, 12, 14),
                    substring(raw, 14, raw.length() - 2),
                    substring(raw, raw.length() - 2, raw.length()),
                    true);
        }
        return ParseResult.invalid("B1/B5原始包长度不足");
    }

    private static String normalizeCommand(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("0x", "")
                .replace("0X", "")
                .replaceAll("[^0-9A-Fa-f]", "")
                .toUpperCase(Locale.ROOT);
    }

    private static String normalizeHex(String value) {
        if (value == null) {
            return null;
        }
        String raw = value.replace("0x", "")
                .replace("0X", "")
                .replaceAll("[^0-9A-Fa-f]", "")
                .toUpperCase(Locale.ROOT);
        return raw.isEmpty() ? null : raw;
    }

    private static String substring(String value, int begin, int end) {
        if (value == null || begin < 0 || end > value.length() || begin >= end) {
            return null;
        }
        return value.substring(begin, end).toUpperCase(Locale.ROOT);
    }

    @Data
    @AllArgsConstructor
    public static class ParseResult {
        private boolean valid;
        private String invalidReason;
        private String commandCode;
        private String rawHex;
        private String physicalActionCode;
        private String operationModeCode;
        private String credentialContent;
        private String executeResultCode;
        private boolean compactFormat;

        public static ParseResult valid(String commandCode,
                                        String rawHex,
                                        String physicalActionCode,
                                        String operationModeCode,
                                        String credentialContent,
                                        String executeResultCode,
                                        boolean compactFormat) {
            return new ParseResult(true, null, commandCode, rawHex, physicalActionCode,
                    operationModeCode, credentialContent, executeResultCode, compactFormat);
        }

        public static ParseResult invalid(String reason) {
            return new ParseResult(false, reason, null, null, null, null, null, null, false);
        }

        /** B1/B5 开门成功只接受协议结果码 0x01。 */
        public boolean isExecuteSuccess() {
            return valid && "01".equalsIgnoreCase(executeResultCode);
        }
    }
}
