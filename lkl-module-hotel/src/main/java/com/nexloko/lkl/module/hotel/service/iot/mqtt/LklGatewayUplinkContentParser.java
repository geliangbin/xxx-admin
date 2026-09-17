package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 自有网关 MQTT 上行 content 动态解析器。
 *
 * <p>外层 51 帧由框架层负责校验；本类按 logType + logSubType 解析 content。
 * 已知类型输出结构化字段，未知类型保留原始 HEX，确保增加新固件指令时后台仍能接收和打印。</p>
 */
public final class LklGatewayUplinkContentParser {

    /** F0/04 前两字节固定；配置回读第三字节既可能是 1~20 槽位，也可能是 00 解绑标记。 */
    private static final byte[] F004_PREFIX = new byte[]{(byte) 0xF0, 0x04};
    private static final int MAX_F004_SLOT = 20;
    private static final int MAX_BATCH_NESTING = 2;

    private LklGatewayUplinkContentParser() {
    }

    public static DecodedContent parse(int logType, int logSubType, byte[] content) {
        return parseInternal(logType & 0xFF, logSubType & 0xFF, safeCopy(content), 0);
    }

    public static String resolveEventName(int logType, int logSubType) {
        int type = logType & 0xFF;
        int subType = logSubType & 0xFF;
        if (type == 0xC1 && subType == 0x01) return "5分钟事件包-网关";
        if (type == 0xC2 && subType == 0x01) return "ESP主控重启成功";
        if (type == 0xC2 && subType == 0x02) return "WIFI恢复出厂设置成功";
        if (type == 0xC2 && subType == 0x03) return "UTC对时成功";
        if (type == 0xC2 && subType == 0x04) return "升级事件-准备成功";
        if (type == 0xC2 && subType == 0x05) return "升级事件-准备升级";
        if (type == 0xC2 && subType == 0x06) return "升级事件-版本一致无需升级";
        if (type == 0xC2 && subType == 0x07) return "升级事件-升级失败";
        if (type == 0xC3 && subType == 0x01) return "上报F0所有配置";
        if (type == 0xC3 && subType == 0x02) return "上传指定F0配置";
        if (type == 0xC3 && subType == 0x03) return "指定设备广播上传-已搜索到";
        if (type == 0xC3 && subType == 0x04) return "指定设备广播上传-未搜索到";
        if (type == 0xC3 && subType == 0x05) return "F004门锁广播-已搜索到";
        if (type == 0xC3 && subType == 0x06) return "F004门锁广播-未搜索到";
        if (type == 0xC4 && subType == 0x01) return "BLE透传门锁日志";
        if (type == 0xC5 && subType == 0x01) return "BLE直连门锁连接成功";
        if (type == 0xC5 && subType == 0x02) return "BLE直连门锁断开连接";
        if (type == 0xCF && subType == 0x01) return "日志打包上传";
        return "未知上行日志";
    }

    private static DecodedContent parseInternal(int logType, int logSubType, byte[] content, int depth) {
        Map<String, Object> fields = new LinkedHashMap<>();
        List<String> warnings = new ArrayList<>();
        fields.put("contentLength", content.length);
        // 先保留协议 content；仅在解析确认内部确实包含敏感 F0/02、F0/09 时移除。
        // F0/01 WiFi 名称属于非敏感配置，必须保留真实 HEX 供调试与 READBACK 精确匹配。
        fields.put("contentHex", LklHexUtils.toHex(content));

        if (logType == 0xC1 && logSubType == 0x01) {
            parseGatewaySnapshot(content, fields, warnings);
        } else if (logType == 0xC2) {
            parseSystemResult(logSubType, content, fields, warnings);
        } else if (logType == 0xC3) {
            parseConfigOrBroadcast(logSubType, content, fields, warnings);
            if ((logSubType == 0x01 || logSubType == 0x02) && containsSensitiveF0Configuration(fields)) {
                fields.put("sensitive", true);
                fields.remove("contentHex");
            }
        } else if (logType == 0xC4 && logSubType == 0x01) {
            parseLockPassthrough(content, fields, warnings);
        } else if (logType == 0xC5 && (logSubType == 0x01 || logSubType == 0x02)) {
            parseBleDirect(logSubType, content, fields, warnings);
        } else if (logType == 0xCF && logSubType == 0x01) {
            parseBatchLogs(content, fields, warnings, depth);
        } else {
            fields.put("recognized", false);
            String text = printableUtf8(content);
            if (text != null) fields.put("contentText", text);
        }

        return new DecodedContent(resolveEventName(logType, logSubType), fields, warnings);
    }

    private static void parseGatewaySnapshot(byte[] content, Map<String, Object> fields, List<String> warnings) {
        fields.put("recognized", true);
        if (content.length < 18) {
            warnings.add("C1/01内容不足18字节，无法完整解析网关5分钟状态包");
            return;
        }
        fields.put("wifiMac", mac(content, 0));
        fields.put("wifiFirmwareVersionHex", hexByte(content[6]));
        fields.put("meshMac", mac(content, 7));
        fields.put("meshFirmwareVersionHex", hexByte(content[13]));
        fields.put("hardwareFlagHex", hexByte(content[14]));
        fields.put("configuredDirectDeviceCount", unsigned(content[15]));
        int stateMask = unsigned(content[16]);
        fields.put("bleDirectStateMask", stateMask);
        fields.put("bleDirectStateMaskHex", hexByte(content[16]));
        List<Boolean> directStates = new ArrayList<>(8);
        for (int index = 0; index < 8; index++) {
            directStates.add((stateMask & (1 << index)) != 0);
        }
        fields.put("bleDirectStates", directStates);
        fields.put("configuredSearchDeviceCount", unsigned(content[17]));
        if (content.length > 18) {
            fields.put("trailingHex", hex(content, 18, content.length));
            warnings.add("C1/01标准长度为18字节，已保留额外内容");
        }
    }

    private static void parseSystemResult(int subType, byte[] content, Map<String, Object> fields, List<String> warnings) {
        fields.put("recognized", subType >= 0x01 && subType <= 0x07);
        if (subType == 0x03) {
            if (content.length < 4) {
                warnings.add("C2/03需要4字节UTC秒");
                return;
            }
            long seconds = unsignedInt32(content, 0);
            fields.put("utcSeconds", seconds);
            fields.put("utcTime", Instant.ofEpochSecond(seconds).toString());
            if (content.length > 4) fields.put("trailingHex", hex(content, 4, content.length));
            return;
        }
        if ((subType >= 0x01 && subType <= 0x02) || (subType >= 0x04 && subType <= 0x07)) {
            parseCommandEcho(content, fields, warnings);
        }
    }

    private static void parseCommandEcho(byte[] content, Map<String, Object> fields, List<String> warnings) {
        if (content.length < 3) {
            warnings.add("回执内容不足3字节，无法解析原始cmdType/cmdSubType/len");
            return;
        }
        int declaredLength = unsigned(content[2]);
        fields.put("echoCmdType", hexByte(content[0]));
        fields.put("echoCmdSubType", hexByte(content[1]));
        fields.put("echoContentLength", declaredLength);
        fields.put("echoContentHex", hex(content, 3, content.length));
        if (declaredLength != content.length - 3) {
            warnings.add("回执内嵌len与实际内容长度不一致：declared=" + declaredLength
                    + ", actual=" + (content.length - 3));
        }
    }

    private static void parseConfigOrBroadcast(int subType, byte[] content, Map<String, Object> fields,
                                               List<String> warnings) {
        fields.put("recognized", subType >= 0x01 && subType <= 0x06);
        if (subType == 0x01) {
            parseF0ConfigChain(content, fields, warnings);
        } else if (subType == 0x02) {
            parseSingleF0Config(content, fields, warnings);
        } else if (subType == 0x03 || subType == 0x04) {
            parseDeviceBroadcast(subType == 0x03, content, fields, warnings);
        } else if (subType == 0x05 || subType == 0x06) {
            parseF004Broadcast(subType == 0x05, content, fields, warnings);
        }
    }

    private static void parseF0ConfigChain(byte[] content, Map<String, Object> fields, List<String> warnings) {
        List<Map<String, Object>> configurations = new ArrayList<>();
        int offset = 0;
        while (offset < content.length) {
            int itemStart = offset;
            boolean hasTypePrefix = unsigned(content[offset]) == 0xF0;
            if (hasTypePrefix) offset++;
            if (content.length - offset < 2) {
                warnings.add("C3/01配置链尾部不足subType+len，offset=" + itemStart);
                fields.put("unparsedHex", hex(content, itemStart, content.length));
                break;
            }
            int configSubType = unsigned(content[offset++]);
            int length = unsigned(content[offset++]);
            if (content.length - offset < length) {
                warnings.add("C3/01配置项长度越界：subType=" + hexByte(configSubType)
                        + ", declared=" + length + ", remaining=" + (content.length - offset));
                fields.put("unparsedHex", hex(content, itemStart, content.length));
                break;
            }
            byte[] value = Arrays.copyOfRange(content, offset, offset + length);
            offset += length;
            Map<String, Object> item = decodeF0Configuration(configSubType, value);
            item.put("hasF0TypePrefix", hasTypePrefix);
            item.put("declaredLength", length);
            configurations.add(item);
        }
        fields.put("configurations", configurations);
        fields.put("configurationCount", configurations.size());
    }

    private static void parseSingleF0Config(byte[] content, Map<String, Object> fields, List<String> warnings) {
        if (content.length == 0) {
            // 某些网关在执行 F0/01、F0/02 后只回 C3/02 + len=0，表示“指令已响应”，
            // 并不会把配置值再次放进 0x51。这个场景不是协议解析失败，不应该产生橙色告警。
            // 调试接口会根据 logId=commandId 从关联下发记录补齐名称/密码用于详情展示。
            fields.put("configurationValuePresent", false);
            fields.put("responseOnly", true);
            return;
        }
        fields.put("configurationValuePresent", true);
        int offset = 0;
        boolean hasTypePrefix = unsigned(content[0]) == 0xF0;
        if (hasTypePrefix) offset++;
        if (offset >= content.length) {
            warnings.add("C3/02只有F0前缀，缺少配置子类型");
            return;
        }
        int configSubType = unsigned(content[offset++]);
        Integer nestedLength = null;
        if (offset < content.length && unsigned(content[offset]) == content.length - offset - 1) {
            nestedLength = unsigned(content[offset++]);
        }
        byte[] value = Arrays.copyOfRange(content, offset, content.length);
        Map<String, Object> config = decodeF0Configuration(configSubType, value);
        config.put("hasF0TypePrefix", hasTypePrefix);
        if (nestedLength != null) config.put("declaredLength", nestedLength);
        fields.put("configuration", config);
    }

    private static Map<String, Object> decodeF0Configuration(int subType, byte[] value) {
        Map<String, Object> config = new LinkedHashMap<>();
        config.put("configType", "F0");
        config.put("configSubType", hexByte(subType));
        config.put("valueLength", value.length);
        boolean sensitive = subType == 0x02 || subType == 0x09;
        config.put("sensitive", sensitive);
        if (subType != 0x09) {
            config.put("valueHex", LklHexUtils.toHex(value));
        }
        if (subType == 0x02) {
            // MQTT 联调台要求展示设备真实回读的 WiFi 密码。
            // 这里保留 sensitive=true 作为字段属性，但不再把业务值替换成固定文案；
            // 日志层由 UplinkEventContext#toSafeLogMap() 单独脱敏，避免密码进入 INFO 日志。
            String wifiPassword = printableUtf8(value);
            if (wifiPassword != null) {
                config.put("wifiPassword", wifiPassword);
                config.put("decodedValue", wifiPassword);
            } else {
                config.put("decodedValue", LklHexUtils.toHex(value));
            }
        } else if (subType == 0x09) {
            // 读卡 A 密钥继续保留原有脱敏策略，避免扩大敏感数据暴露面。
            config.put("decodedValue", "读卡A密钥已隐藏");
        }
        if (subType == 0x01) {
            String ssid = printableUtf8(value);
            if (ssid != null) config.put("wifiName", ssid);
        } else if (subType == 0x04 && value.length >= 7) {
            int marker = unsigned(value[0]);
            String childMac = mac(value, 1);
            config.put("f004Marker", marker);
            config.put("f004MarkerHex", hexByte(value[0]));
            config.put("childMac", childMac);
            if (marker == 0) {
                config.put("operation", "解绑/删除BLE直连门锁配置");
                config.put("unbind", true);
                config.put("markerInterpretation", "00=解绑/删除配置");
            } else if (marker >= 1 && marker <= MAX_F004_SLOT) {
                config.put("slotIndex", marker);
                config.put("slotHex", hexByte(value[0]));
                config.put("markerInterpretation", "网关级BLE直连槽位" + marker);
                if ("FFFFFFFFFFFF".equals(childMac)) {
                    config.put("operation", "旧版清槽回读（仅兼容解析）");
                    config.put("legacyClearSlot", true);
                } else {
                    config.put("operation", "配置BLE直连门锁");
                }
            } else {
                config.put("markerInterpretation", "非法/未支持F004标记");
            }
            if (value.length > 7) config.put("trailingHex", hex(value, 7, value.length));
        }
        return config;
    }

    private static void parseDeviceBroadcast(boolean expectedFound, byte[] content, Map<String, Object> fields,
                                             List<String> warnings) {
        if (content.length < 7) {
            warnings.add("C3/03或C3/04至少需要MAC(6B)+RSSI/FF(1B)");
            return;
        }
        fields.put("deviceMac", mac(content, 0));
        int marker = unsigned(content[6]);
        boolean found = expectedFound && marker != 0xFF;
        fields.put("found", found);
        if (found) {
            fields.put("signalStrength", signed(content[6]));
            fields.put("broadcastHex", hex(content, 7, content.length));
        } else {
            fields.put("notFoundMarkerHex", hexByte(content[6]));
            if (marker != 0xFF) warnings.add("未搜索到广播的固定标识应为FF");
            if (content.length > 7) fields.put("trailingHex", hex(content, 7, content.length));
        }
    }

    private static void parseF004Broadcast(boolean expectedFound, byte[] content, Map<String, Object> fields,
                                           List<String> warnings) {
        if (content.length < 10) {
            warnings.add("C3/05或C3/06至少需要F004+slot(3B)+MAC(6B)+RSSI/FF(1B)");
            return;
        }
        boolean prefixMatched = isValidF004Marker(content);
        fields.put("configMarker", hex(content, 0, Math.min(3, content.length)));
        fields.put("configMarkerMatched", prefixMatched);
        int slot = unsigned(content[2]);
        fields.put("slotIndex", slot);
        fields.put("slotHex", hexByte(content[2]));
        if (!prefixMatched) warnings.add("F004广播内容必须为F004 + 1~20号槽位");
        fields.put("childMac", mac(content, 3));
        int marker = unsigned(content[9]);
        boolean found = expectedFound && marker != 0xFF;
        fields.put("found", found);
        if (found) {
            fields.put("signalStrength", signed(content[9]));
            fields.put("broadcastHex", hex(content, 10, content.length));
        } else {
            fields.put("notFoundMarkerHex", hexByte(content[9]));
            if (marker != 0xFF) warnings.add("F004未搜索到广播的固定标识应为FF");
            if (content.length > 10) fields.put("trailingHex", hex(content, 10, content.length));
        }
    }

    private static void parseLockPassthrough(byte[] content, Map<String, Object> fields, List<String> warnings) {
        fields.put("recognized", true);
        if (content.length < 6) {
            warnings.add("C4/01至少需要门锁MAC 6字节");
            return;
        }
        fields.put("lockMac", mac(content, 0));
        byte[] lockLog = Arrays.copyOfRange(content, 6, content.length);
        fields.put("lockLogLength", lockLog.length);
        fields.put("lockLogHex", LklHexUtils.toHex(lockLog));
        String text = printableUtf8(lockLog);
        if (text != null) fields.put("lockLogText", text);
    }

    private static void parseBleDirect(int subType, byte[] content, Map<String, Object> fields,
                                       List<String> warnings) {
        fields.put("recognized", true);
        if (content.length < 9) {
            warnings.add("C5/01或C5/02至少需要F004+slot(3B)+MAC(6B)");
            return;
        }
        boolean prefixMatched = isValidF004Marker(content);
        fields.put("configMarker", hex(content, 0, 3));
        fields.put("configMarkerMatched", prefixMatched);
        int slot = unsigned(content[2]);
        fields.put("slotIndex", slot);
        fields.put("slotHex", hexByte(content[2]));
        if (!prefixMatched) warnings.add("BLE直连事件内容必须为F004 + 1~20号槽位");
        fields.put("childMac", mac(content, 3));
        boolean connectedBySubType = subType == 0x01;
        fields.put("connected", connectedBySubType);
        if (content.length >= 10) {
            int state = unsigned(content[9]);
            fields.put("state", state);
            fields.put("stateHex", hexByte(content[9]));
            if ((state == 0x01) != connectedBySubType) {
                warnings.add("C5子类型与content状态字节不一致");
            }
            if (content.length > 10) fields.put("trailingHex", hex(content, 10, content.length));
        } else {
            fields.put("stateSource", "由C5子类型推导");
            warnings.add("兼容协议表内容9字节写法；建议固件使用10字节并附带状态字节");
        }
    }

    private static boolean isValidF004Marker(byte[] content) {
        if (content == null || content.length < 3 || !startsWith(content, F004_PREFIX)) {
            return false;
        }
        int slot = unsigned(content[2]);
        return slot >= 1 && slot <= MAX_F004_SLOT;
    }

    private static void parseBatchLogs(byte[] content, Map<String, Object> fields, List<String> warnings, int depth) {
        fields.put("recognized", true);
        if (content.length == 0) {
            warnings.add("CF/01缺少1字节日志条数");
            return;
        }
        int declaredCount = unsigned(content[0]);
        fields.put("declaredLogCount", declaredCount);
        List<Map<String, Object>> logs = new ArrayList<>();
        int offset = 1;
        for (int index = 0; index < declaredCount; index++) {
            if (content.length - offset < 3) {
                warnings.add("CF/01第" + (index + 1) + "条日志缺少type/subType/len");
                break;
            }
            int nestedType = unsigned(content[offset++]);
            int nestedSubType = unsigned(content[offset++]);
            int nestedLength = unsigned(content[offset++]);
            if (content.length - offset < nestedLength) {
                warnings.add("CF/01第" + (index + 1) + "条日志长度越界：declared=" + nestedLength
                        + ", remaining=" + (content.length - offset));
                offset -= 3;
                break;
            }
            byte[] nestedContent = Arrays.copyOfRange(content, offset, offset + nestedLength);
            offset += nestedLength;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("index", index + 1);
            item.put("logType", hexByte(nestedType));
            item.put("logSubType", hexByte(nestedSubType));
            item.put("contentLength", nestedLength);
            item.put("eventName", resolveEventName(nestedType, nestedSubType));
            if (depth < MAX_BATCH_NESTING && !(nestedType == 0xCF && nestedSubType == 0x01)) {
                DecodedContent decoded = parseInternal(nestedType, nestedSubType, nestedContent, depth + 1);
                item.put("decoded", decoded.getFields());
                if (!decoded.getWarnings().isEmpty()) item.put("warnings", decoded.getWarnings());
            } else {
                item.put("contentHex", LklHexUtils.toHex(nestedContent));
            }
            logs.add(item);
        }
        fields.put("actualLogCount", logs.size());
        fields.put("logs", logs);
        if (logs.size() != declaredCount) warnings.add("CF/01声明日志条数与成功解析条数不一致");
        if (offset < content.length) fields.put("unparsedHex", hex(content, offset, content.length));
    }

    @SuppressWarnings("unchecked")
    private static boolean containsSensitiveF0Configuration(Map<String, Object> fields) {
        Object single = fields.get("configuration");
        if (single instanceof Map && Boolean.TRUE.equals(((Map<String, Object>) single).get("sensitive"))) {
            return true;
        }
        Object multiple = fields.get("configurations");
        if (multiple instanceof List) {
            for (Object item : (List<?>) multiple) {
                if (item instanceof Map && Boolean.TRUE.equals(((Map<String, Object>) item).get("sensitive"))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static byte[] safeCopy(byte[] value) {
        return value == null ? new byte[0] : Arrays.copyOf(value, value.length);
    }

    private static boolean startsWith(byte[] value, byte[] prefix) {
        if (value.length < prefix.length) return false;
        for (int index = 0; index < prefix.length; index++) {
            if (value[index] != prefix[index]) return false;
        }
        return true;
    }

    private static String printableUtf8(byte[] value) {
        if (value == null || value.length == 0) return "";
        String text = new String(value, StandardCharsets.UTF_8);
        if (!Arrays.equals(text.getBytes(StandardCharsets.UTF_8), value)) return null;
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            if (Character.isISOControl(character) && !Character.isWhitespace(character)) return null;
        }
        return text;
    }

    private static String mac(byte[] value, int offset) {
        return hex(value, offset, offset + 6);
    }

    private static String hex(byte[] value, int from, int to) {
        int start = Math.max(0, Math.min(from, value.length));
        int end = Math.max(start, Math.min(to, value.length));
        return LklHexUtils.toHex(Arrays.copyOfRange(value, start, end));
    }

    private static String hexByte(byte value) {
        return String.format("%02X", unsigned(value));
    }

    private static String hexByte(int value) {
        return String.format("%02X", value & 0xFF);
    }

    private static int unsigned(byte value) {
        return value & 0xFF;
    }

    private static int signed(byte value) {
        return value;
    }

    private static long unsignedInt32(byte[] value, int offset) {
        return ((long) unsigned(value[offset]) << 24)
                | ((long) unsigned(value[offset + 1]) << 16)
                | ((long) unsigned(value[offset + 2]) << 8)
                | unsigned(value[offset + 3]);
    }

    public static final class DecodedContent {
        private final String eventName;
        private final Map<String, Object> fields;
        private final List<String> warnings;

        private DecodedContent(String eventName, Map<String, Object> fields, List<String> warnings) {
            this.eventName = eventName;
            this.fields = new LinkedHashMap<>(fields);
            this.warnings = new ArrayList<>(warnings);
        }

        public String getEventName() {
            return eventName;
        }

        public Map<String, Object> getFields() {
            return new LinkedHashMap<>(fields);
        }

        public List<String> getWarnings() {
            return new ArrayList<>(warnings);
        }
    }
}
