package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 自有网关 MQTT 下行 content 动态解析器。
 *
 * <p>外层 0x50 帧由框架层严格校验；本类按照协议文档中的 cmdType + cmdSubType
 * 解释 content，供调试接口和正式命令下发链路输出一致的结构化日志。未知指令保留
 * 原始 HEX，不阻断后续新增固件指令。</p>
 */
public final class LklGatewayDownlinkContentParser {

    private static final String UNKNOWN_COMMAND = "未知下行指令";

    private LklGatewayDownlinkContentParser() {
    }

    public static DecodedContent parse(int cmdType, int cmdSubType, byte[] content) {
        int type = cmdType & 0xFF;
        int subType = cmdSubType & 0xFF;
        byte[] body = content == null ? new byte[0] : Arrays.copyOf(content, content.length);
        Map<String, Object> fields = new LinkedHashMap<>();
        List<String> warnings = new ArrayList<>();
        String commandName = resolveCommandName(type, subType);

        fields.put("recognized", !UNKNOWN_COMMAND.equals(commandName));
        fields.put("contentLength", body.length);
        fields.put("contentHex", LklHexUtils.toHex(body));

        if (type == 0xF0) {
            commandName = parseConfiguration(subType, body, fields, warnings, commandName);
        } else if (type == 0xF1) {
            parseControl(subType, body, fields, warnings);
        } else if (type == 0xF2) {
            parseSystemRequest(subType, body, fields, warnings);
        } else if (type == 0xF3) {
            parsePassthrough(subType, body, fields, warnings);
        } else {
            String text = printableUtf8(body);
            if (text != null) {
                fields.put("contentText", text);
            }
        }

        if (Boolean.TRUE.equals(fields.get("sensitive"))) {
            // 不仅脱敏 decodedValue，也必须覆盖最外层 contentHex，避免 payloadJson 再次保存密码/密钥。
            fields.put("contentHex", "<REDACTED>");
        }
        return new DecodedContent(commandName, resolveCategory(type), fields, warnings);
    }

    public static String resolveCommandName(int cmdType, int cmdSubType) {
        int type = cmdType & 0xFF;
        int subType = cmdSubType & 0xFF;
        if (type == 0xF0) {
            switch (subType) {
                case 0x01: return "配置WIFI名称";
                case 0x02: return "配置WIFI密码";
                case 0x03: return "配置内网服务器IP和端口";
                case 0x04: return "配置BLE直连门锁";
                case 0x05: return "配置搜索从机设备广播";
                case 0x06: return "配置L2工作模式";
                case 0x07: return "配置有效卡读卡模式";
                case 0x08: return "配置读卡扇区";
                case 0x09: return "配置读卡A密钥";
                case 0x0A: return "配置有效M1卡取电标识归零阈值";
                case 0x0B: return "配置身份证取电标识归零阈值";
                case 0x0C: return "配置门锁取电标识归零阈值";
                case 0x0D: return "配置人体存在取电标识归零阈值";
                case 0x0E: return "配置欢迎模式廊灯亮阈值";
                case 0x0F: return "配置即将断电语音延时";
                case 0x10: return "配置L1断电延时";
                case 0x11: return "配置指示灯工作模式";
                case 0x12: return "配置本地取电工作模式";
                case 0x13: return "配置累计用电量";
                case 0x14: return "配置用电功率阈值";
                case 0x15: return "配置店标识";
                case 0x16: return "透传MESH配置指令";
                case 0x17: return "配置插卡取电场景";
                case 0x18: return "配置拔卡断电场景";
                case 0x19: return "配置卫浴场景开";
                case 0x1A: return "配置卫浴场景关";
                default: return UNKNOWN_COMMAND;
            }
        }
        if (type == 0xF1) {
            switch (subType) {
                case 0x01: return "指令取电或断电";
                case 0x02: return "按UTC时间段取电";
                case 0x03: return "立即断电并清空取电标识";
                case 0x04: return "立即执行欢迎模式";
                case 0x05: return "L1继电器控制";
                case 0x06: return "L2继电器控制";
                case 0x07: return "闪烁联网指示灯3秒";
                case 0x08: return "WIFI固件升级（上行协议C2/04~07回显示例F108）";
                case 0x09: return "F1/09（当前上传协议未确认用途）";
                case 0x0A: return "UTC对时";
                default: return UNKNOWN_COMMAND;
            }
        }
        if (type == 0xF2) {
            switch (subType) {
                case 0x01: return "请求上传F0全部配置";
                case 0x02: return "请求上传指定配置";
                case 0x03: return "请求立即上报5分钟事件包";
                case 0x10: return "执行设备重启";
                case 0x11: return "WIFI主控恢复出厂设置";
                default: return UNKNOWN_COMMAND;
            }
        }
        if (type == 0xF3) {
            switch (subType) {
                case 0x01: return "云端指令通过BLE透传到门锁";
                case 0x02: return "云端指令通过串口透传到MESH模块";
                default: return UNKNOWN_COMMAND;
            }
        }
        return UNKNOWN_COMMAND;
    }

    private static String resolveCategory(int cmdType) {
        if (cmdType == 0xF0) return "配置类型指令";
        if (cmdType == 0xF1) return "控制类型指令";
        if (cmdType == 0xF2) return "系统参数上报请求";
        if (cmdType == 0xF3) return "透传类型指令";
        return "未知类型";
    }

    private static String parseConfiguration(int subType,
                                             byte[] content,
                                             Map<String, Object> fields,
                                             List<String> warnings,
                                             String commandName) {
        switch (subType) {
            case 0x01:
                fields.put("wifiName", printableUtf8(content));
                if (content.length > 32) warnings.add("F0/01 WIFI名称超过协议最大32字节");
                break;
            case 0x02:
                fields.put("sensitive", true);
                fields.put("decodedValue", "<WIFI密码已脱敏>");
                if (content.length > 32) warnings.add("F0/02 WIFI密码超过协议最大32字节");
                break;
            case 0x03:
                fields.put("serverEndpoint", printableUtf8(content));
                break;
            case 0x04:
                requireExactLength(content, 7, "F0/04", warnings);
                if (content.length >= 1) {
                    int slot = unsigned(content[0]);
                    fields.put("slotIndex", slot);
                    fields.put("slotHex", hexByte(content[0]));
                    fields.put("deviceKind", "BLE门锁");
                    fields.put("connectionPolicy", "直连并保持长连接，断开后主动重连");
                    if (slot == 0) {
                        fields.put("operation", "未定义");
                        warnings.add("协议文档未定义F00400=解绑，禁止把00解释为正式解绑指令");
                        commandName = "F004未知操作";
                    } else {
                        fields.put("operation", "配置BLE直连设备");
                        fields.put("slotInterpretation", "网关级BLE直连槽位" + slot);
                        commandName = String.format("配置BLE直连门锁（F004%02X）", slot);
                    }
                }
                if (content.length >= 7) fields.put("childMac", mac(content, 1));
                break;
            case 0x05:
                requireExactLength(content, 7, "F0/05", warnings);
                if (content.length >= 1) {
                    int slot = unsigned(content[0]);
                    fields.put("slotIndex", slot);
                    fields.put("slotHex", hexByte(content[0]));
                    commandName = "配置搜索第" + slot + "个从机设备广播";
                }
                if (content.length >= 7) fields.put("childMac", mac(content, 1));
                break;
            case 0x06:
                parseOneByteMode(content, fields, warnings, "F0/06", "mode",
                        "FF=廊灯模式, 01=跟随L1模式");
                break;
            case 0x07:
                parseOneByteMode(content, fields, warnings, "F0/07", "cardMode",
                        "FF=任意卡取电, 01=加密房卡取电");
                break;
            case 0x08:
                parseOneByteMode(content, fields, warnings, "F0/08", "sector",
                        "范围00-0F");
                if (content.length == 1 && unsigned(content[0]) > 0x0F) {
                    warnings.add("F0/08读卡扇区超出00-0F范围");
                }
                break;
            case 0x09:
                requireExactLength(content, 6, "F0/09", warnings);
                fields.put("sensitive", true);
                fields.put("decodedValue", "<读卡A密钥已脱敏>");
                break;
            case 0x0A:
            case 0x0B:
            case 0x0C:
            case 0x0D:
                parseOneByteMode(content, fields, warnings, "F0/" + hexByte(subType),
                        "zeroThresholdCount", "单位=次");
                break;
            case 0x0E:
            case 0x0F:
            case 0x10:
                parseOneByteMode(content, fields, warnings, "F0/" + hexByte(subType),
                        "delaySeconds", "单位=秒");
                break;
            case 0x11:
                parseOneByteMode(content, fields, warnings, "F0/11", "indicatorMode",
                        "FF=正常工作, 01=关闭指示灯");
                break;
            case 0x12:
                parseOneByteMode(content, fields, warnings, "F0/12", "localPowerMode",
                        "FF=正常工作, 01=关闭本地取电");
                break;
            case 0x13:
                parseUnsignedInt32(content, fields, warnings, "F0/13", "accumulatedEnergyWh", "WH");
                break;
            case 0x14:
                parseUnsignedInt32(content, fields, warnings, "F0/14", "powerThresholdW", "W");
                break;
            case 0x15:
                requireExactLength(content, 6, "F0/15", warnings);
                if (content.length >= 6) fields.put("storeIdentifierHex", hex(content, 0, 6));
                break;
            case 0x16:
                fields.put("meshCommandHex", LklHexUtils.toHex(content));
                break;
            case 0x17:
            case 0x18:
            case 0x19:
            case 0x1A:
                fields.put("meshSceneContentHex", LklHexUtils.toHex(content));
                break;
            default:
                break;
        }
        return commandName;
    }

    private static void parseControl(int subType,
                                     byte[] content,
                                     Map<String, Object> fields,
                                     List<String> warnings) {
        switch (subType) {
            case 0x01:
                if (content.length != 1 && content.length != 5) {
                    warnings.add("F1/01内容长度应为1字节或5字节，实际=" + content.length);
                }
                if (content.length >= 1) {
                    int state = unsigned(content[0]);
                    fields.put("powerFlag", state);
                    fields.put("powerFlagHex", hexByte(content[0]));
                    fields.put("powerAction", state == 0x01 ? "取电" : state == 0x00 ? "断电" : "未知状态");
                }
                if (content.length >= 5) putUtc(fields, "scheduledOff", unsignedInt32(content, 1));
                break;
            case 0x02:
                requireExactLength(content, 8, "F1/02", warnings);
                if (content.length >= 8) {
                    putUtc(fields, "start", unsignedInt32(content, 0));
                    putUtc(fields, "end", unsignedInt32(content, 4));
                }
                break;
            case 0x03:
            case 0x04:
            case 0x05:
            case 0x06:
            case 0x07:
                parseOneByteMode(content, fields, warnings, "F1/" + hexByte(subType),
                        "value", "参见指令定义");
                break;
            case 0x08:
                if (content.length > 0 && content[0] == '{') {
                    String otaJson = new String(content, StandardCharsets.UTF_8);
                    fields.put("otaContentJson", otaJson);
                    try {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> ota = JsonUtils.parseObject(otaJson, Map.class);
                        if (ota != null) {
                            fields.put("productId", ota.get("productId"));
                            fields.put("deviceId", ota.get("deviceId"));
                            fields.put("hardwareversion", ota.get("hardwareversion"));
                            fields.put("filepath", ota.get("filepath"));
                            fields.put("softwareversion", ota.get("softwareversion"));
                            fields.put("time", ota.get("time"));
                            if (ota.get("positionNo") != null) fields.put("positionNo", ota.get("positionNo"));
                            fields.put("otaTargetType", ota.get("positionNo") == null ? "gateway" : "subdevice");
                            if (ota.get("filepath") == null || String.valueOf(ota.get("filepath")).trim().isEmpty()) {
                                warnings.add("F1/08 OTA JSON缺少filepath，硬件无法下载固件");
                            }
                        }
                    } catch (Exception ex) {
                        warnings.add("F1/08 OTA JSON解析失败: " + ex.getMessage());
                    }
                } else if (content.length == 1) {
                    // 兼容历史 F1080105。新 OTA 下发不会再使用该格式，因为它无法携带固件URL。
                    fields.put("otaTargetType", "gateway-legacy-no-url");
                    fields.put("firmwareVersionHex", hexByte(content[0]));
                    warnings.add("历史F1/08仅1B版本号，不包含filepath，不能用于需要URL下载的完整OTA");
                } else if (content.length == 8) {
                    // 兼容上一版子设备扩展，仍提示缺少URL。
                    fields.put("otaTargetType", "subdevice-legacy-no-url");
                    fields.put("positionNo", unsigned(content[0]));
                    fields.put("targetMac", LklHexUtils.toHex(Arrays.copyOfRange(content, 1, 7)));
                    fields.put("firmwareVersionHex", hexByte(content[7]));
                    warnings.add("历史子设备F1/08扩展不包含filepath，不能用于需要URL下载的完整OTA");
                } else {
                    warnings.add("F1/08 OTA content应为UTF-8 JSON，实际长度=" + content.length);
                    fields.put("otaContentHex", LklHexUtils.toHex(content));
                }
                break;
            case 0x09:
                fields.put("unconfirmedContentHex", LklHexUtils.toHex(content));
                warnings.add("当前上传协议未确认F1/09用途；历史代码曾把它解释为WIFI固件升级");
                break;
            case 0x0A:
                requireExactLength(content, 4, "F1/0A", warnings);
                if (content.length >= 4) putUtc(fields, "utc", unsignedInt32(content, 0));
                break;
            default:
                break;
        }
    }

    private static void parseSystemRequest(int subType,
                                           byte[] content,
                                           Map<String, Object> fields,
                                           List<String> warnings) {
        if (subType == 0x02) {
            requireExactLength(content, 2, "F2/02", warnings);
            if (content.length >= 2) {
                fields.put("requestedCmdType", hexByte(content[0]));
                fields.put("requestedCmdSubType", hexByte(content[1]));
                fields.put("requestedCommandName", resolveCommandName(unsigned(content[0]), unsigned(content[1])));
            }
            return;
        }
        if (subType == 0x01 || subType == 0x03 || subType == 0x10 || subType == 0x11) {
            parseOneByteMode(content, fields, warnings, "F2/" + hexByte(subType),
                    "trigger", "协议定义通常为FF或01");
        }
    }

    private static void parsePassthrough(int subType,
                                         byte[] content,
                                         Map<String, Object> fields,
                                         List<String> warnings) {
        if (subType == 0x01) {
            if (content.length < 6) {
                warnings.add("F3/01至少需要6字节门锁MAC，实际=" + content.length);
                return;
            }
            fields.put("childMac", mac(content, 0));
            fields.put("passthroughBytes", content.length - 6);
            fields.put("passthroughHex", hex(content, 6, content.length));
            if (content.length == 6) warnings.add("F3/01只有门锁MAC，没有可透传的门锁指令内容");
        } else if (subType == 0x02) {
            fields.put("meshPassthroughBytes", content.length);
            fields.put("meshPassthroughHex", LklHexUtils.toHex(content));
        }
    }

    private static void parseOneByteMode(byte[] content,
                                         Map<String, Object> fields,
                                         List<String> warnings,
                                         String command,
                                         String field,
                                         String definition) {
        requireExactLength(content, 1, command, warnings);
        if (content.length >= 1) {
            fields.put(field, unsigned(content[0]));
            fields.put(field + "Hex", hexByte(content[0]));
            fields.put(field + "Definition", definition);
        }
    }

    private static void parseUnsignedInt32(byte[] content,
                                           Map<String, Object> fields,
                                           List<String> warnings,
                                           String command,
                                           String field,
                                           String unit) {
        requireExactLength(content, 4, command, warnings);
        if (content.length >= 4) {
            fields.put(field, unsignedInt32(content, 0));
            fields.put(field + "Unit", unit);
        }
    }

    private static void putUtc(Map<String, Object> fields, String prefix, long seconds) {
        fields.put(prefix + "UtcSeconds", seconds);
        fields.put(prefix + "UtcTime", Instant.ofEpochSecond(seconds).toString());
    }

    private static void requireExactLength(byte[] content, int expected, String command, List<String> warnings) {
        if (content.length != expected) {
            warnings.add(command + "内容长度应为" + expected + "字节，实际=" + content.length);
        }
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
        return LklHexUtils.toHex(Arrays.copyOfRange(value, from, to));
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

    private static long unsignedInt32(byte[] value, int offset) {
        return ((long) unsigned(value[offset]) << 24)
                | ((long) unsigned(value[offset + 1]) << 16)
                | ((long) unsigned(value[offset + 2]) << 8)
                | unsigned(value[offset + 3]);
    }

    public static final class DecodedContent {
        private final String commandName;
        private final String category;
        private final Map<String, Object> fields;
        private final List<String> warnings;

        private DecodedContent(String commandName,
                               String category,
                               Map<String, Object> fields,
                               List<String> warnings) {
            this.commandName = commandName;
            this.category = category;
            this.fields = new LinkedHashMap<>(fields);
            this.warnings = new ArrayList<>(warnings);
        }

        public String getCommandName() {
            return commandName;
        }

        public String getCategory() {
            return category;
        }

        public Map<String, Object> getFields() {
            return new LinkedHashMap<>(fields);
        }

        public List<String> getWarnings() {
            return new ArrayList<>(warnings);
        }
    }
}
