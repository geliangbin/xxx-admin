package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayChinaTimeSync;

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
        if (type == 0xC2 && subType == 0x03) return "北京时间对时成功（回显）";
        if (type == 0xC2 && subType == 0x04) return "升级事件-升级成功";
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
        // 先保留协议 content。F0/02 WiFi 密码允许在 MQTT debug API 中查看，但普通日志必须脱敏；
        // F0/09 读卡A密钥属于不可暴露配置，解析确认包含 F0/09 后再移除外层 contentHex。
        fields.put("contentHex", LklHexUtils.toHex(content));

        if (logType == 0xC1 && logSubType == 0x01) {
            parseGatewaySnapshot(content, fields, warnings);
        } else if (logType == 0xC2) {
            parseSystemResult(logSubType, content, fields, warnings);
        } else if (logType == 0xC3) {
            parseConfigOrBroadcast(logSubType, content, fields, warnings);
            if (logSubType == 0x01 || logSubType == 0x02) {
                if (containsF0Configuration(fields, 0x02)) {
                    fields.put("containsWifiPassword", true);
                    fields.put("sensitive", true);
                }
                if (containsF0Configuration(fields, 0x09)) {
                    // F0/09 是读卡 A 密钥：结构化字段继续保留“已隐藏”，同时不在持久化/API 视图暴露
                    // 外层 contentHex，避免密钥通过整段配置链反向泄露。
                    fields.put("containsReadCardKey", true);
                    fields.put("sensitive", true);
                    fields.remove("contentHex");
                }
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
            long wireSeconds = unsignedInt32(content, 0);
            fields.put("timeEncoding", "CHINA_UTC_PLUS_8");
            fields.put("wireSeconds", wireSeconds);
            if (wireSeconds >= GatewayChinaTimeSync.CHINA_OFFSET_SECONDS) {
                long utcSeconds = GatewayChinaTimeSync.toUtcSeconds(wireSeconds);
                fields.put("chinaTime", GatewayChinaTimeSync.formatChinaTime(wireSeconds));
                fields.put("utcSeconds", utcSeconds);
                fields.put("utcTime", Instant.ofEpochSecond(utcSeconds).toString());
            } else {
                warnings.add("C2/03北京时间编码小于28800，无法还原真实UTC；保留原始wireSeconds");
            }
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
            item.put("recordLength", length + 3);
            // 调试台“F0 配置明细”需要看到每一条配置对应的协议 HEX。
            // F0/09 是读卡 A 密钥，仍然禁止通过 recordHex 反向暴露。
            if (configSubType != 0x09) {
                item.put("recordHex", "F0" + hexByte(configSubType) + hexByte(length) + LklHexUtils.toHex(value));
            }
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
        int canonicalLength = nestedLength != null ? nestedLength : value.length;
        if (configSubType != 0x09 && canonicalLength == value.length) {
            config.put("recordLength", canonicalLength + 3);
            config.put("recordHex", "F0" + hexByte(configSubType) + hexByte(canonicalLength) + LklHexUtils.toHex(value));
        }
        fields.put("configuration", config);
    }

    private static Map<String, Object> decodeF0Configuration(int subType, byte[] value) {
        Map<String, Object> config = new LinkedHashMap<>();
        config.put("configType", "F0");
        config.put("configSubType", hexByte(subType));
        config.put("configName", resolveF0ConfigurationName(subType));
        config.put("valueLength", value.length);
        boolean sensitive = subType == 0x02 || subType == 0x09;
        config.put("sensitive", sensitive);
        if (subType != 0x09) {
            config.put("valueHex", LklHexUtils.toHex(value));
        }

        if (subType == 0x01) {
            String ssid = printableUtf8(value);
            if (ssid != null) {
                config.put("wifiName", ssid);
                config.put("decodedValue", ssid);
            }
        } else if (subType == 0x02) {
            // MQTT 联调台允许查看设备真实回读的 WiFi 密码；普通 INFO/WARN 日志由
            // UplinkEventContext#toSafeLogMap() 统一脱敏。
            String wifiPassword = printableUtf8(value);
            if (wifiPassword != null) {
                config.put("wifiPassword", wifiPassword);
                config.put("decodedValue", wifiPassword);
            } else {
                config.put("decodedValue", LklHexUtils.toHex(value));
            }
        } else if (subType == 0x03) {
            String endpoint = printableUtf8(value);
            if (endpoint != null) {
                config.put("internalServerEndpoint", endpoint);
                config.put("decodedValue", endpoint);
            }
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
                config.put("decodedValue", "解绑门锁 " + childMac);
            } else if (marker >= 1 && marker <= MAX_F004_SLOT) {
                config.put("slotIndex", marker);
                config.put("slotHex", hexByte(value[0]));
                config.put("markerInterpretation", "网关级BLE直连槽位" + marker);
                if ("FFFFFFFFFFFF".equals(childMac)) {
                    config.put("operation", "旧版清槽回读（仅兼容解析）");
                    config.put("legacyClearSlot", true);
                    config.put("decodedValue", "槽位" + marker + "：空/旧版清槽");
                } else {
                    config.put("operation", "配置BLE直连门锁");
                    config.put("decodedValue", "槽位" + marker + "：" + childMac);
                }
            } else {
                config.put("markerInterpretation", "非法/未支持F004标记");
                config.put("decodedValue", "marker=" + marker + "，MAC=" + childMac);
            }
            if (value.length > 7) config.put("trailingHex", hex(value, 7, value.length));
        } else if (subType == 0x05 && value.length >= 7) {
            int searchIndex = unsigned(value[0]);
            String deviceMac = mac(value, 1);
            config.put("searchIndex", searchIndex);
            config.put("searchIndexHex", hexByte(value[0]));
            config.put("deviceMac", deviceMac);
            config.put("decodedValue", "搜索位" + searchIndex + "：" + deviceMac);
            if (value.length > 7) config.put("trailingHex", hex(value, 7, value.length));
        } else if (subType == 0x06 && value.length >= 1) {
            int mode = unsigned(value[0]);
            String text = mode == 0xFF ? "廊灯模式" : mode == 0x01 ? "跟随L1模式" : "未知模式";
            config.put("mode", mode);
            config.put("modeHex", hexByte(value[0]));
            config.put("decodedValue", text);
        } else if (subType == 0x07 && value.length >= 1) {
            int mode = unsigned(value[0]);
            String text = mode == 0xFF ? "任意卡可以取电" : mode == 0x01 ? "加密房卡取电" : "未知模式";
            config.put("mode", mode);
            config.put("modeHex", hexByte(value[0]));
            config.put("decodedValue", text);
        } else if (subType == 0x08 && value.length >= 1) {
            int sector = unsigned(value[0]);
            config.put("readCardSector", sector);
            config.put("readCardSectorHex", hexByte(value[0]));
            config.put("decodedValue", "扇区 " + sector);
            // PDF 同一页“指令内容=0x05(默认)”与“解释=默认0x02”互相矛盾，因此只解释实发字节。
            config.put("protocolNote", "协议文档默认值存在0x05/0x02两种描述，当前仅按实发字节解析");
        } else if (subType == 0x09) {
            config.put("decodedValue", "读卡A密钥已隐藏");
        } else if (subType >= 0x0A && subType <= 0x0D && value.length >= 1) {
            int count = unsigned(value[0]);
            config.put("thresholdCount", count);
            config.put("unit", "次");
            config.put("decodedValue", count + " 次");
        } else if (subType >= 0x0E && subType <= 0x10 && value.length >= 1) {
            int seconds = unsigned(value[0]);
            config.put("delaySeconds", seconds);
            config.put("unit", "秒");
            config.put("decodedValue", seconds + " 秒");
        } else if (subType == 0x11 && value.length >= 1) {
            int mode = unsigned(value[0]);
            String text = mode == 0xFF ? "指示灯正常工作" : mode == 0x01 ? "关闭指示灯" : "未知模式";
            config.put("indicatorMode", mode);
            config.put("indicatorModeHex", hexByte(value[0]));
            config.put("decodedValue", text);
        } else if (subType == 0x12 && value.length >= 1) {
            int mode = unsigned(value[0]);
            String text = mode == 0xFF ? "本地取电正常工作" : mode == 0x01 ? "关闭本地取电" : "未知模式";
            config.put("localPowerMode", mode);
            config.put("localPowerModeHex", hexByte(value[0]));
            config.put("decodedValue", text);
        } else if (subType == 0x13 && value.length >= 4) {
            long energy = unsignedInt32(value, 0);
            config.put("accumulatedEnergyWh", energy);
            config.put("unit", "Wh");
            config.put("decodedValue", energy + " Wh");
            if (value.length > 4) config.put("trailingHex", hex(value, 4, value.length));
        } else if (subType == 0x14 && value.length >= 4) {
            long power = unsignedInt32(value, 0);
            config.put("powerThresholdW", power);
            config.put("unit", "W");
            config.put("decodedValue", power + " W");
            if (value.length > 4) config.put("trailingHex", hex(value, 4, value.length));
        } else if (subType == 0x15) {
            config.put("storeIdentifierHex", LklHexUtils.toHex(value));
            config.put("decodedValue", LklHexUtils.toHex(value));
        } else if (subType == 0x16) {
            config.put("meshCommandHex", LklHexUtils.toHex(value));
            config.put("decodedValue", "MESH透传 " + value.length + "B");
        } else if (subType >= 0x17 && subType <= 0x1A) {
            config.put("sceneContentHex", LklHexUtils.toHex(value));
            config.put("decodedValue", "场景配置 " + value.length + "B");
        } else if (value.length > 0 && subType != 0x09) {
            String text = printableUtf8(value);
            config.put("decodedValue", text != null ? text : LklHexUtils.toHex(value));
        }
        return config;
    }

    private static String resolveF0ConfigurationName(int subType) {
        switch (subType & 0xFF) {
            case 0x01: return "配置WIFI名称";
            case 0x02: return "配置WIFI密码";
            case 0x03: return "内容服务器IP端口号";
            case 0x04: return "配置BLE直连门锁";
            case 0x05: return "配置搜索从机广播";
            case 0x06: return "L2工作模式";
            case 0x07: return "有效卡读卡模式";
            case 0x08: return "配置读卡扇区";
            case 0x09: return "配置读卡A密钥";
            case 0x0A: return "有效M1卡取电标识归零阈值";
            case 0x0B: return "身份证取电标识归零阈值";
            case 0x0C: return "门锁取电标识归零阈值";
            case 0x0D: return "人体存在感应取电标识归零阈值";
            case 0x0E: return "欢迎模式廊灯亮阈值";
            case 0x0F: return "延时播报即将断电语音";
            case 0x10: return "执行L1断电延时阈值";
            case 0x11: return "联网指示灯工作模式";
            case 0x12: return "本地取电工作模式";
            case 0x13: return "累计用电量";
            case 0x14: return "用电功率阈值";
            case 0x15: return "店标识";
            case 0x16: return "MESH配置透传";
            case 0x17: return "插卡取电场景";
            case 0x18: return "拔卡断电场景";
            case 0x19: return "卫浴场景开";
            case 0x1A: return "卫浴场景关";
            default: return "未知F0配置";
        }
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
        // BLE协议P16/P17：B0(19B)指令执行回执，B1(20B)物理操作日志，二者不可混同。
        if(lockLog.length==19 && (lockLog[0]&0xFF)==0xB0){
            fields.put("bleMessageType", "B0_COMMAND_RESULT");
            fields.put("bleCommandTypeHex", hex(lockLog,1,2));
            fields.put("bleCommandSequence", ((long)(lockLog[2]&0xFF)<<16)|((long)(lockLog[3]&0xFF)<<8)|(lockLog[4]&0xFF));
            fields.put("bleDataSourceHex", hex(lockLog,5,6));
            fields.put("bleResultCodeHex", hex(lockLog,6,7));
            fields.put("bleResultSuccess", (lockLog[6]&0xFF)==0x01);
            String embeddedMac=mac(lockLog,13);
            fields.put("bleReportedLockMac",embeddedMac);
            if(!embeddedMac.equalsIgnoreCase(mac(content,0)))warnings.add("B0内层门锁MAC与C4前缀不一致，不得关联远程开锁");
        } else if(lockLog.length==20 && (lockLog[0]&0xFF)==0xB1){
            fields.put("bleMessageType", "B1_PHYSICAL_LOG_NOT_COMMAND_ACK");
            fields.put("blePhysicalModeHex", hex(lockLog,8,9));
            fields.put("bleActionModeHex", hex(lockLog,14,15));
            fields.put("bleResultCodeHex", hex(lockLog,19,20));
            fields.put("bleResultSuccess", (lockLog[19]&0xFF)==0x01);
            // B1序号是日志序号而非A4下发序号，不得据此对开锁指令ACK打标。
        }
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
    private static boolean containsF0Configuration(Map<String, Object> fields, int targetSubType) {
        String target = hexByte(targetSubType);
        Object single = fields.get("configuration");
        if (single instanceof Map) {
            Object subType = ((Map<String, Object>) single).get("configSubType");
            if (subType != null && target.equalsIgnoreCase(String.valueOf(subType))) return true;
        }
        Object multiple = fields.get("configurations");
        if (multiple instanceof List) {
            for (Object item : (List<?>) multiple) {
                if (!(item instanceof Map)) continue;
                Object subType = ((Map<String, Object>) item).get("configSubType");
                if (subType != null && target.equalsIgnoreCase(String.valueOf(subType))) return true;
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
