package com.nexloko.lkl.module.hotel.service.log;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * B1/B5 门锁物理记录严格解析器。
 *
 * <p>飞房、非入住外开、入住期非客人开锁属于高敏感告警，核心判断必须只使用
 * 协议原始字段，禁止根据描述文字里的“外开、成功、小程序”等关键词猜测。</p>
 */
public final class LockPhysicalRecordParser {

    private static final int FULL_PACKET_MIN_HEX_LENGTH = 40;
    private static final int COMPACT_B5_MIN_HEX_LENGTH = 24;
    private static final Pattern MARKED_RAW_PATTERN = Pattern.compile("(?i)(?:原始数据|raw|data|payload\\.data)\\s*[:：=]\\s*(?:0x)?([0-9a-f]{8,})");
    private static final Pattern HEX_TOKEN_PATTERN = Pattern.compile("(?i)(?:0x)?([0-9a-f]{8,})");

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

        // 优先从 contentStr 提取完整原始包；兼容历史数据里“B1 物理动作回包：原始数据=B1...”这类展示文本。
        // 禁止把整段中文展示文本直接 normalize 后当原始包，否则会把前缀里的 B1 与真正报文拼成 B1B1...，字段整体错位。
        String raw = extractRawPacket(logDO.getContentStr(), cmd);
        if (StrUtil.isBlank(raw)) {
            raw = extractRawPacket(logDO.getContent(), cmd);
        }
        if (StrUtil.isBlank(raw)) {
            raw = extractRawPacket(logDO.getDescription(), cmd);
        }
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

    private static String extractRawPacket(String value, String cmd) {
        if (StrUtil.isBlank(value) || StrUtil.isBlank(cmd)) {
            return null;
        }
        Matcher marked = MARKED_RAW_PATTERN.matcher(value);
        if (marked.find()) {
            String raw = normalizeHex(marked.group(1));
            if (isPacket(raw, cmd)) {
                return raw;
            }
        }
        String compact = normalizeHex(value);
        if (isPacket(compact, cmd)) {
            return compact;
        }
        String longest = null;
        Matcher matcher = HEX_TOKEN_PATTERN.matcher(value);
        while (matcher.find()) {
            String raw = normalizeHex(matcher.group(1));
            if (!isPacket(raw, cmd)) {
                continue;
            }
            if (longest == null || raw.length() > longest.length()) {
                longest = raw;
            }
        }
        return longest;
    }

    private static boolean isPacket(String raw, String cmd) {
        return StrUtil.isNotBlank(raw) && raw.startsWith(cmd) && (raw.length() & 1) == 0;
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
