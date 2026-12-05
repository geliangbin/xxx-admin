package com.nexloko.lkl.module.hotel.service.log;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import lombok.Data;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 门锁日志协议展示解码器。
 *
 * <p>这里严格区分三类概念，禁止再把相同的十六进制值跨字段解释：</p>
 * <ol>
 *     <li><b>物理动作模式</b>：B1/B5 展示协议中的真实物理动作码；A4 只展示“触发开锁”这种业务动作，
 *     其他非物理报文统一展示“非物理动作”，但绝不把 A4 功能码当作 B1/B5 物理动作码；</li>
 *     <li><b>操作模式</b>：B1/B5 解析 operationMode，A1/A2/A4 解析各自的功能模式；</li>
 *     <li><b>数据来源</b>：只解析到独立 dataSource 字段，禁止拼接进操作模式；</li>
 *     <li><b>执行结果</b>：只从 B0/B1/B4/B5 的 result 字段或明确的执行结果字段解析。</li>
 * </ol>
 *
 * <p>BLE A4 的功能模式 0x01~0x0E 与 B1/B5 物理动作码 0x01~0x0E 数值重叠，
 * 但语义完全不同。例如 A4/0x04 是“客户卡单开普通权限”，B1/0x04 才是“关门成功”。
 * 本类通过“指令头 + 字段位置”决定码表，杜绝此前页面将 A4/0x04 显示成关门成功的问题。</p>
 */
public final class LockLogProtocolDecoder {

    private static final Pattern HEX_PACKET_PATTERN = Pattern.compile("(?i)(?:0x)?([0-9a-f]{8,})");
    private static final Pattern RESULT_CODE_PATTERN = Pattern.compile("(?i)(?:执行结果|结果码)[^()（）]{0,40}[（(]([0-9a-f]{2})[)）]");
    private static final Pattern PHYSICAL_CODE_PATTERN = Pattern.compile(
            "(?i)(?:物理动作模式|物理动作)[^()（），,\\r\\n]{0,40}[（(](?:0x)?([0-9a-f]{2})[)）]");
    private static final Pattern OPERATION_CODE_PATTERN = Pattern.compile("(?i)(?:操作模式|功能模式)[^()（）]{0,50}[（(]([0-9a-f]{2})[)）]");
    private static final Pattern PHYSICAL_OPERATION_CODE_PATTERN = Pattern.compile(
            "(?i)操作模式[^()（），,\\r\\n]{0,40}[（(](?:0x)?([0-9a-f]{2})[)）]");

    private static final Map<String, CodeName> PHYSICAL_ACTIONS;
    private static final Map<String, CodeName> B1_OPERATION_MODES;
    private static final Map<String, CodeName> A1_FUNCTION_MODES;
    private static final Map<String, CodeName> A2_SETTING_MODES;
    private static final Map<String, CodeName> A4_FUNCTION_MODES;
    private static final Map<String, String> B0_DATA_SOURCES;
    private static final Map<String, String> EXECUTE_RESULTS;

    static {
        Map<String, CodeName> physical = new LinkedHashMap<String, CodeName>();
        put(physical, "01", "OUTSIDE_OPEN", "外开门");
        put(physical, "02", "INSIDE_OPEN", "内开门");
        put(physical, "03", "KEY_OPEN", "钥匙开门");
        put(physical, "04", "DOOR_CLOSE_SUCCESS", "关门成功");
        put(physical, "05", "ANTI_LOCK_OPEN", "反锁开启");
        put(physical, "06", "ANTI_LOCK_CLOSE", "反锁关闭");
        put(physical, "07", "LATCH_OUT", "斜舌出");
        put(physical, "08", "LATCH_IN", "斜舌进去");
        put(physical, "09", "LOW_POWER_40_ALARM", "低于40%电量报警");
        put(physical, "0A", "LOW_POWER_20_ALARM", "低于20%电量报警");
        put(physical, "0B", "FAKE_LOCK_ALARM", "假锁预警");
        put(physical, "0C", "CLUTCH_DELAY_CLOSE", "离合延时关闭电机");
        put(physical, "0D", "CLUTCH_AUTO_CLOSE", "离合自动关闭电机");
        put(physical, "0E", "CLUTCH_OPEN", "离合电机开启");
        put(physical, "0F", "DOOR_MAGNET_OPEN", "门磁开关舌-开");
        put(physical, "10", "DOOR_MAGNET_CLOSE", "门磁开关舌-关");
        put(physical, "FF", "NON_PHYSICAL_ACTION", "非物理动作");
        PHYSICAL_ACTIONS = Collections.unmodifiableMap(physical);

        Map<String, CodeName> operations = new LinkedHashMap<String, CodeName>();
        put(operations, "10", "CUSTOMER_CARD_SWIPE", "客户卡刷卡");
        put(operations, "11", "OTHER_CARD_SWIPE", "其他卡刷卡");
        put(operations, "12", "FLOOR_CARD_SWIPE", "楼层卡刷卡");
        put(operations, "13", "BUILDING_CARD_SWIPE", "楼栋卡刷卡");
        put(operations, "14", "ID_CARD_SWIPE", "身份证刷卡");
        put(operations, "15", "BLUETOOTH_UNLOCK", "蓝牙开锁");
        put(operations, "16", "PASSWORD_UNLOCK", "密码按键开锁");
        put(operations, "17", "QRCODE_UNLOCK", "扫码开锁");
        put(operations, "18", "DRY_CONTACT_UNLOCK", "干接点开锁");
        put(operations, "19", "TEST_A_CARD", "测试A卡");
        put(operations, "1A", "TEST_B_CARD_UNLOCK", "测试B卡开锁");
        put(operations, "1B", "OFFLINE_CARD_UNLOCK", "离线制卡开锁");
        put(operations, "FF", "PHYSICAL_ACTION", "物理动作");
        B1_OPERATION_MODES = Collections.unmodifiableMap(operations);

        Map<String, CodeName> a1 = new LinkedHashMap<String, CodeName>();
        put(a1, "01", "A1_TEST_MODE", "进入测试模式");
        put(a1, "02", "A1_CLOUD_UPGRADE", "进入云升级模式");
        put(a1, "03", "A1_UPGRADE_BANK1", "升级bank1区代码");
        put(a1, "04", "A1_RESTART_TOUCH", "重启触摸芯片");
        put(a1, "05", "A1_VOICE_ON", "开启语音");
        put(a1, "06", "A1_VOICE_OFF", "关闭语音");
        put(a1, "07", "A1_KEY_ON", "开启按键功能");
        put(a1, "08", "A1_KEY_OFF", "关闭按键功能");
        put(a1, "09", "A1_NORMALLY_OPEN", "常开模式");
        put(a1, "0A", "A1_FACTORY_RESET_KEEP_LOG", "恢复出厂设置（保留历史记录）");
        put(a1, "0B", "A1_CLEAR_LOCK_LOG", "清除门锁日志");
        put(a1, "0C", "A1_RESTART_DEVICE", "重启设备");
        put(a1, "0D", "A1_BLE_UPGRADE", "进入蓝牙升级模式");
        put(a1, "0E", "A1_FORCE_FACTORY_RESET", "强制恢复出厂设置");
        put(a1, "0F", "A1_CLEAR_LOCK_LOG", "清除门锁日志");
        A1_FUNCTION_MODES = Collections.unmodifiableMap(a1);

        Map<String, CodeName> a2 = new LinkedHashMap<String, CodeName>();
        put(a2, "01", "A2_SET_CARD_SECTOR", "设置卡扇区");
        put(a2, "02", "A2_SET_SECTOR_PASSWORD", "设置卡扇区密码");
        put(a2, "03", "A2_SET_PAIR_MAC", "设置接收配对设备MAC");
        put(a2, "04", "A2_SET_CREDENTIAL", "设置卡凭证");
        put(a2, "05", "A2_DELETE_CREDENTIAL", "删除卡凭证");
        put(a2, "06", "A2_SET_BUILDING_FLOOR", "设置楼栋楼层标识");
        put(a2, "07", "A2_SET_SUITE", "设置套房标识");
        put(a2, "08", "A2_UPLOAD_HISTORY", "上传门锁历史记录");
        put(a2, "09", "A2_SET_HOTEL_ID", "设置酒店ID");
        put(a2, "0A", "A2_SET_CUSTOMER_BASE_ID", "设置客户卡基准ID");
        put(a2, "0B", "A2_SET_BUILDING_PASS_BASE_ID", "设置楼栋/通卡基准ID");
        put(a2, "0C", "A2_UPLOAD_CONFIG", "上传对应配置信息");
        put(a2, "0D", "A2_UPLOAD_CREDENTIAL", "上传凭证值");
        put(a2, "0E", "A2_SET_FLOOR_BASE_ID", "设置楼层卡基准ID");
        put(a2, "0F", "A2_SET_BROADCAST_INTERVAL", "设置广播时间间隔");
        put(a2, "10", "A2_SET_ROOM_GROUP", "设置房号分组信息");
        A2_SETTING_MODES = Collections.unmodifiableMap(a2);

        Map<String, CodeName> a4 = new LinkedHashMap<String, CodeName>();
        put(a4, "01", "A4_BLE_EMERGENCY", "蓝牙应急权限开锁");
        put(a4, "02", "A4_BLE_NORMAL", "蓝牙普通权限开锁");
        put(a4, "03", "A4_CUSTOMER_CARD_EMERGENCY", "客户卡单开应急权限");
        put(a4, "04", "A4_CUSTOMER_CARD_NORMAL", "客户卡单开普通权限");
        put(a4, "05", "A4_FLOOR_NORMAL", "楼层普通权限开锁");
        put(a4, "06", "A4_FLOOR_EMERGENCY", "楼层应急权限开锁");
        put(a4, "07", "A4_BUILDING_NORMAL", "楼栋普通权限开锁");
        put(a4, "08", "A4_BUILDING_EMERGENCY", "楼栋应急权限开锁");
        put(a4, "09", "A4_ALL_PASS_EMERGENCY", "全通应急权限开锁");
        put(a4, "0A", "A4_ALL_PASS_NORMAL", "全通普通权限开锁");
        put(a4, "0B", "A4_SUITE_NORMAL", "套房普通权限开锁");
        put(a4, "0C", "A4_SUITE_EMERGENCY", "套房应急权限开锁");
        put(a4, "0D", "A4_DRY_CONTACT_NORMAL", "干接点普通权限开锁");
        put(a4, "0E", "A4_DRY_CONTACT_EMERGENCY", "干接点应急权限开锁");
        A4_FUNCTION_MODES = Collections.unmodifiableMap(a4);

        Map<String, String> sources = new LinkedHashMap<String, String>();
        sources.put("C0", "手机蓝牙");
        sources.put("C1", "制作房卡");
        sources.put("C2", "楼层卡");
        sources.put("C3", "楼栋卡");
        sources.put("C4", "通卡");
        sources.put("C5", "M1卡ID凭证设置");
        sources.put("C6", "身份证ID设置");
        sources.put("C7", "专属密码凭证设置");
        sources.put("C8", "二维码凭证");
        sources.put("C9", "RCU远程");
        sources.put("CA", "套房卡");
        sources.put("CB", "离线制客房卡");
        sources.put("CC", "多卡开门");
        sources.put("CD", "临时制卡");
        B0_DATA_SOURCES = Collections.unmodifiableMap(sources);

        Map<String, String> results = new LinkedHashMap<String, String>();
        results.put("01", "执行成功");
        results.put("02", "删除一个凭证成功");
        results.put("03", "删除所有凭证成功");
        results.put("04", "操作凭证失败");
        results.put("05", "没有找到凭证");
        results.put("06", "指令操作码没有找到");
        results.put("E0", "未激活状态");
        results.put("E1", "指令格式失败");
        results.put("E2", "校验位失败");
        results.put("E3", "校验密码失败");
        results.put("E4", "已反锁，不可开锁");
        results.put("E5", "指令时间过期");
        results.put("E6", "普通开锁失败，基准ID过期");
        results.put("E7", "楼层开锁失败，通卡基准ID过期");
        results.put("E8", "楼栋开锁失败，通卡基准ID过期");
        results.put("E9", "楼层标识错误");
        results.put("EA", "楼栋标识错误");
        results.put("EB", "套房外门标识错误");
        results.put("EC", "套房内门标识错误");
        results.put("ED", "凭证不存在");
        results.put("EE", "CPU卡读卡失败");
        results.put("EF", "未配置主机MAC");
        results.put("F0", "扇区密码错误");
        results.put("F1", "房号不匹配，离线制卡");
        results.put("F2", "房号对应MAC不匹配");
        results.put("F3", "离线基准ID过期");
        results.put("F4", "未到入住时间");
        results.put("F5", "多门卡开锁失败，基准ID过期");
        results.put("F6", "多门卡开锁失败，不在时间段内");
        results.put("F7", "临时卡开锁失败，基准ID过期");
        EXECUTE_RESULTS = Collections.unmodifiableMap(results);
    }

    private LockLogProtocolDecoder() {
    }

    /**
     * 统一门锁日志列表和导出使用的指令名称。指令代码后缀按各自指令头解释，
     * B1/B5 的操作模式从物理记录单独读取，B0 的功能模式由已核验的配对下发补充。
     */
    public static String displayCommandName(String commandCode, String rawHex, LogDO log) {
        String head = normalizeCommand(commandCode);
        if (head == null) return null;
        String suffix = commandCode.length() == 4 ? normalizeHexByte(commandCode.substring(2)) : null;
        String hex = UnifiedLockLogProtocol.packet(rawHex);
        if (hex != null && !hex.startsWith(head)) hex = null;
        return switch (head) {
            case "A0", "A3" -> downlinkName(head);
            case "A1", "A2", "A4" -> downlinkModeName(head, suffix, hex);
            case "B0" -> executionReplyName(suffix);
            case "B1", "B5" -> physicalRecordName(head, suffix, hex, log);
            case "B2" -> configUploadName(suffix, hex);
            case "B3" -> credentialUploadName(hex != null && hex.length() == 40
                    ? UnifiedLockLogProtocol.byteAt(hex, 11)
                    : normalizeHexByte(log == null ? null : log.getFunctionMode()));
            case "B4" -> "网关执行回包（原指令未记录）";
            default -> "未知指令 " + commandCode;
        };
    }

    private static String downlinkName(String head) {
        return switch (head) {
            case "A0" -> "门锁对时";
            case "A1" -> "门锁功能指令";
            case "A2" -> "门锁设置指令";
            case "A3" -> "升级卡指令";
            case "A4" -> "开锁";
            default -> null;
        };
    }

    private static String downlinkModeName(String head, String mode, String hex) {
        String name = downlinkName(head);
        if (mode == null) return name + "（模式未记录）";
        Map<String, CodeName> modes = switch (head) {
            case "A1" -> A1_FUNCTION_MODES;
            case "A2" -> A2_SETTING_MODES;
            default -> A4_FUNCTION_MODES;
        };
        if ("A4".equals(head) && hex != null && hex.length() == 20 && !isOneOf(mode, "0D", "0E")) {
            return "翼数网关不支持的A4开锁模式 " + mode;
        }
        if ("A2".equals(head) && hex != null && hex.length() == 38) {
            if ("04".equals(mode)) {
                return "设置卡凭证" + optionalBracket(credentialModeName(UnifiedLockLogProtocol.byteAt(hex, 9)));
            }
            if ("0C".equals(mode)) {
                return "查询配置" + optionalBracket(configItemName(UnifiedLockLogProtocol.byteAt(hex, 14)));
            }
        }
        return modeName(modes, mode, name + "未知模式");
    }

    private static String executionReplyName(String originalHead) {
        if (originalHead == null) return "执行回包（原指令未记录）";
        String name = downlinkName(originalHead);
        if (name == null) return "执行回包（未知原指令 " + originalHead + "）";
        return name + "执行回包" + (isOneOf(originalHead, "A1", "A2", "A4") ? "（模式未记录）" : "");
    }

    private static String physicalRecordName(String head, String actionCode, String hex, LogDO log) {
        String operationCode = null;
        int length = hex == null ? 0 : hex.length();
        boolean b5 = "B5".equals(head);
        if (length == 40 || (b5 && length > 40)) {
            actionCode = UnifiedLockLogProtocol.byteAt(hex, 8);
            operationCode = UnifiedLockLogProtocol.byteAt(hex, 14);
        } else if (b5 && length >= 24) {
            actionCode = UnifiedLockLogProtocol.byteAt(hex, 5);
            operationCode = UnifiedLockLogProtocol.byteAt(hex, 6);
        } else if (log != null) {
            String text = joinText(log.getDescription(), log.getContentStr());
            actionCode = firstNotBlank(actionCode, normalizeHexByte(log.getFunctionMode()),
                    extractCode(PHYSICAL_CODE_PATTERN, text));
            operationCode = extractCode(PHYSICAL_OPERATION_CODE_PATTERN, text);
        }

        String action = "FF".equals(actionCode) ? null : modeName(PHYSICAL_ACTIONS, actionCode, "未知物理动作");
        String operation = "FF".equals(operationCode) ? null : modeName(B1_OPERATION_MODES, operationCode, "未知操作模式");
        if (action != null && operation != null) return operation + " · " + action;
        return firstNotBlank(action, operation, "物理记录（动作与操作模式未标明）");
    }

    private static String configUploadName(String mode, String hex) {
        if (hex != null && hex.length() == 32 && !"A2".equals(UnifiedLockLogProtocol.byteAt(hex, 5))) {
            return "配置信息上传（原指令头异常）";
        }
        return "配置信息上传" + optionalBracket(mode == null ? "模式未记录" : configItemName(mode));
    }

    private static String configItemName(String mode) {
        String name = modeName(A2_SETTING_MODES, mode, "未知模式");
        return name != null && name.startsWith("设置") ? name.substring(2) : name;
    }

    private static String modeName(Map<String, CodeName> modes, String code, String unknown) {
        if (code == null) return null;
        CodeName entry = modes.get(code);
        return entry == null ? unknown + " " + code : entry.name;
    }

    /**
     * 解码一条门锁日志。任何字段解析失败都只返回“未知/空”，不会抛出异常影响日志列表。
     */
    public static DecodeResult decode(LogDO log) {
        DecodeResult result = new DecodeResult();
        if (log == null) {
            applyResultStatus(result, null, null, null, null);
            return result;
        }

        String text = joinText(log.getDescription(), log.getContentStr(), log.getContent(), log.getExecuteResult(),
                log.getSource(), log.getSendCmd(), log.getFunctionMode());
        String rawHex = extractRawHex(log);
        String storedCmd = normalizeCommand(log.getCmd());
        String rawCmd = normalizeCommand(safeSubstring(rawHex, 0, 2));
        String cmd = resolveEffectiveCommand(storedCmd, rawCmd, rawHex, log, text);
        result.setCommandCode(cmd);
        result.setRawHex(rawHex);

        if ("B1".equals(cmd) || "B5".equals(cmd)) {
            decodePhysicalRecord(result, log, rawHex, text);
        } else if ("B0".equals(cmd)) {
            decodeB0(result, log, rawHex, text);
        } else if ("B4".equals(cmd)) {
            decodeB4(result, log, rawHex, text);
        } else if ("A4".equals(cmd)) {
            decodeA4(result, log, rawHex, text);
        } else if ("A2".equals(cmd)) {
            decodeFunctionMode(result, log, rawHex, text, A2_SETTING_MODES, resolveA2ModeCode(log, rawHex, text), "门锁设置");
        } else if ("A3".equals(cmd)) {
            setOperation(result, "A3_UPGRADE_CARD", null, "升级卡指令");
        } else if ("A1".equals(cmd)) {
            decodeFunctionMode(result, log, rawHex, text, A1_FUNCTION_MODES, resolveA1ModeCode(log, rawHex, text), "门锁功能设置");
        } else if ("A0".equals(cmd)) {
            setOperation(result, "A0_TIME_SYNC", null, "门锁对时");
        } else if ("B2".equals(cmd)) {
            decodeB2(result, log, rawHex, text);
        } else if ("B3".equals(cmd)) {
            decodeB3(result, log, rawHex, text);
        } else {
            decodeFallback(result, log, text);
        }

        // 页面要求每条日志都有物理动作展示，但必须避免把 A4 功能模式码误当成 B1/B5 物理动作码。
        // B1/B5 保留协议真实动作及真实动作码；A4 使用不带协议码的“触发开锁”；其余为“非物理动作”。
        ensurePhysicalAction(result, log, cmd, text);

        String resultCode = firstNotBlank(result.getExecuteResultCode(), extractCode(RESULT_CODE_PATTERN, text));
        if (StrUtil.isBlank(resultCode) && isResultPacket(cmd)) {
            resultCode = normalizeHexByte(log.getExecuteResult());
        }
        String resultName = firstNotBlank(result.getExecuteResultName(), resultName(resultCode));
        if (StrUtil.isBlank(resultName) && isResultPacket(cmd)) {
            resultName = normalizeResultText(log.getExecuteResult());
        }
        result.setExecuteResultCode(normalizeHexByte(resultCode));
        result.setExecuteResultName(resultName);
        applyResultStatus(result, log.getType(), result.getExecuteResultCode(), resultName, cmd);
        return result;
    }

    /**
     * 真实协议指令以完整原始报文头为准。
     *
     * <p>历史 B端日志曾出现 cmd=A4、sendCmd/contentStr=完整 B0 回包的错位数据，
     * 导致详情里“协议指令=开锁A4，下发指令=完整B0包”。对于 type=2 的设备上传/回包，
     * 只要完整原始报文是 B0/B1/B2/B3/B4/B5，就必须用报文头作为实际协议指令。</p>
     */
    private static String resolveEffectiveCommand(String storedCmd, String rawCmd, String rawHex, LogDO log, String text) {
        if (isReplyPacketCommand(rawCmd) && shouldPreferRawPacketCommand(storedCmd, rawCmd, rawHex, log, text)) {
            return rawCmd;
        }
        return firstNotBlank(storedCmd, rawCmd);
    }

    private static boolean shouldPreferRawPacketCommand(String storedCmd, String rawCmd, String rawHex, LogDO log, String text) {
        if (StrUtil.isBlank(rawCmd) || StrUtil.equalsIgnoreCase(storedCmd, rawCmd)) {
            return StrUtil.isNotBlank(rawCmd);
        }
        if (log != null && log.getType() != null && log.getType() == 2) {
            return true;
        }
        if (isOneOf(storedCmd, "A0", "A1", "A2", "A3", "A4") && isReplyPacketCommand(rawCmd)) {
            return true;
        }
        String joined = joinText(rawHex, text, log == null ? null : log.getSource(), log == null ? null : log.getPlatformSource(), log == null ? null : log.getLogScene());
        return containsAny(joined, "B端小程序", "B端蓝牙上传", "C端蓝牙上传", "蓝牙上传", "设备回包", "门锁回包");
    }

    private static boolean isReplyPacketCommand(String cmd) {
        return isOneOf(cmd, "B0", "B1", "B2", "B3", "B4", "B5");
    }

    private static void decodePhysicalRecord(DecodeResult out, LogDO log, String rawHex, String text) {
        String physicalCode = null;
        String operationCode = null;
        String resultCode = null;

        String cmd = out == null ? null : out.getCommandCode();
        if (isHex(rawHex)) {
            if (rawHex.length() >= 40) {
                physicalCode = safeSubstring(rawHex, 16, 18);
                operationCode = safeSubstring(rawHex, 28, 30);
                resultCode = safeSubstring(rawHex, rawHex.length() - 2, rawHex.length());
            } else if ("B5".equals(cmd) && rawHex.length() >= 24) {
                // 翼数 B5 紧凑格式：B5 + UTC(4B) + physical(1B) + operation(1B) + content + result(1B)。
                // B1 不允许套用 B5 紧凑格式，否则会把内容字段误切成 0C/0E/18，页面就会出现“离合/干接点”的假动作。
                physicalCode = safeSubstring(rawHex, 10, 12);
                operationCode = safeSubstring(rawHex, 12, 14);
                resultCode = safeSubstring(rawHex, rawHex.length() - 2, rawHex.length());
            }
        }

        physicalCode = firstNotBlank(normalizeHexByte(physicalCode), normalizeHexByte(log.getFunctionMode()),
                extractCode(PHYSICAL_CODE_PATTERN, text), physicalCodeFromName(text));
        operationCode = firstNotBlank(normalizeHexByte(operationCode), extractCode(OPERATION_CODE_PATTERN, text),
                operationCodeFromName(text));
        resultCode = firstNotBlank(normalizeHexByte(resultCode), extractCode(RESULT_CODE_PATTERN, text),
                resultCodeFromName(text));

        CodeName physical = PHYSICAL_ACTIONS.get(physicalCode);
        if (physical != null) {
            out.setPhysicalActionMode(physical.key);
            out.setPhysicalActionCode(physicalCode);
            out.setPhysicalActionModeName(physical.name);
        } else if (StrUtil.isNotBlank(physicalCode)) {
            out.setPhysicalActionMode("UNKNOWN_PHYSICAL_ACTION");
            out.setPhysicalActionCode(physicalCode);
            out.setPhysicalActionModeName("未知物理动作");
        }

        CodeName operation = B1_OPERATION_MODES.get(operationCode);
        if (isRcuRelatedLog(log, text) && "15".equalsIgnoreCase(operationCode)) {
            // 翼数 RCU 干接点开锁后，部分门锁 B1 仍按历史协议上报 operation=0x15。
            // 只要已由 A4 指令序号匹配为 RCU 上报，页面就展示“干接点开锁”，不要再误导为手机蓝牙。
            setOperation(out, "DRY_CONTACT_UNLOCK", operationCode, "干接点开锁");
        } else if (operation != null) {
            setOperation(out, operation.key, operationCode, operation.name);
        } else if (StrUtil.isNotBlank(operationCode)) {
            setOperation(out, "UNKNOWN_OPERATION", operationCode, "未知操作模式");
        } else {
            // source 是平台/通道来源，不是 B1/B5 操作模式，不能再拿 source 填充操作模式。
            setOperation(out, "UNKNOWN_OPERATION", null, "未知操作模式");
        }

        out.setExecuteResultCode(resultCode);
        out.setExecuteResultName(resultName(resultCode));
    }

    private static void decodeB0(DecodeResult out, LogDO log, String rawHex, String text) {
        String sendCommand = null;
        String sourceCode = null;
        String resultCode = null;
        if (isHex(rawHex) && rawHex.length() >= 38) {
            sendCommand = safeSubstring(rawHex, 2, 4);
            sourceCode = safeSubstring(rawHex, 10, 12);
            resultCode = safeSubstring(rawHex, 12, 14);
        }
        sourceCode = firstNotBlank(normalizeHexByte(sourceCode), dataSourceCodeFromName(log.getSource()),
                dataSourceCodeFromName(text));
        resultCode = firstNotBlank(normalizeHexByte(resultCode), extractCode(RESULT_CODE_PATTERN, text),
                resultCodeFromName(text));
        String sourceName = dataSourceName(sourceCode);
        String sendName = commandName(firstNotBlank(sendCommand, log.getSendCmd()));

        out.setDataSourceCode(sourceCode);
        out.setDataSourceName(sourceName);
        // B0 的数据来源是独立字段，操作模式只展示“执行回调（原下发指令）”，禁止混入数据来源。
        setOperation(out, "B0_EXECUTE_CALLBACK", null,
                "执行回调" + optionalBracket(firstNotBlank(sendName, sendCommand)));
        out.setExecuteResultCode(resultCode);
        out.setExecuteResultName(resultName(resultCode));
    }

    private static void decodeB4(DecodeResult out, LogDO log, String rawHex, String text) {
        String resultCode = null;
        if (isHex(rawHex) && rawHex.length() >= 22) {
            resultCode = safeSubstring(rawHex, 8, 10);
        }
        resultCode = firstNotBlank(normalizeHexByte(resultCode), extractCode(RESULT_CODE_PATTERN, text),
                resultCodeFromName(text));
        setOperation(out, "B4_A4_CALLBACK", null, "A4干接点开锁执行回调");
        out.setExecuteResultCode(resultCode);
        out.setExecuteResultName(resultName(resultCode));
    }

    private static void decodeB2(DecodeResult out, LogDO log, String rawHex, String text) {
        String modeCode = normalizeHexByte(log.getFunctionMode());
        if (StrUtil.isBlank(modeCode) && isHex(rawHex)) {
            if (rawHex.length() >= 32) {
                // BLE B2：B2 + 当前UTC(4B) + 原下发指令头A2(1B) + 指令序号(3B)
                //        + 上传模式(1B) + 上传内容(6B)，上传模式位于 byte9。
                modeCode = safeSubstring(rawHex, 18, 20);
            } else if (rawHex.length() >= 6 && "A2".equals(safeSubstring(rawHex, 2, 4))) {
                // 兼容早期仅保存为“B2 A2 模式 内容”的裁剪日志。
                modeCode = safeSubstring(rawHex, 4, 6);
            }
        }
        modeCode = firstNotBlank(modeCode, extractCode(OPERATION_CODE_PATTERN, text));
        CodeName mode = A2_SETTING_MODES.get(modeCode);
        String name = mode == null ? "配置信息上传" : "配置信息上传：" + mode.name;
        setOperation(out, "B2_CONFIG_UPLOAD", modeCode, name);
    }

    private static void decodeB3(DecodeResult out, LogDO log, String rawHex, String text) {
        String credentialModeCode = normalizeHexByte(log.getFunctionMode());
        if (StrUtil.isBlank(credentialModeCode) && isHex(rawHex) && rawHex.length() >= 40) {
            // BLE B3：B3 + UTC(4B) + 当前查询序号(1B) + 凭证序号(1B)
            //        + 凭证指令ID(4B) + 开门权限及凭证方式(1B) + 截止UTC(4B) + 凭证内容(4B)。
            credentialModeCode = safeSubstring(rawHex, 22, 24);
        }
        credentialModeCode = firstNotBlank(credentialModeCode, extractCode(OPERATION_CODE_PATTERN, text));
        setOperation(out, "B3_CREDENTIAL_UPLOAD", credentialModeCode,
                credentialUploadName(credentialModeCode));
    }

    private static String credentialUploadName(String modeCode) {
        String normalized = normalizeHexByte(modeCode);
        if (StrUtil.isBlank(normalized)) return "凭证信息上传";
        return "凭证信息上传" + optionalBracket(credentialModeName(normalized));
    }

    private static String credentialModeName(String modeCode) {
        int value = Integer.parseInt(modeCode, 16);
        String permission = (value & 0x80) != 0 ? "应急权限" : "普通权限";
        String typeName = switch (value & 0x7F) {
            case 0x01 -> "身份证凭证";
            case 0x02 -> "M1卡凭证";
            case 0x04 -> "密码凭证";
            case 0x08 -> "二维码凭证";
            default -> "未知凭证类型 " + modeCode;
        };
        return permission + " / " + typeName;
    }

    private static void decodeA4(DecodeResult out, LogDO log, String rawHex, String text) {
        String modeCode = resolveA4ModeCode(log, rawHex, text);
        boolean beancommSmallCommand = isBeancommSmallA4(log, rawHex, text);
        if (beancommSmallCommand && StrUtil.isNotBlank(modeCode)
                && !"0D".equals(modeCode) && !"0E".equals(modeCode)) {
            // 翼数网关 A4 小指令只定义 0D/0E。即便数值与 BLE A4 其它模式重叠，也不能套用 BLE 语义。
            setOperation(out, "A4_BEANCOMM_UNSUPPORTED", modeCode, "翼数网关不支持的A4开锁模式");
            return;
        }
        CodeName mode = A4_FUNCTION_MODES.get(modeCode);
        if (mode != null) {
            setOperation(out, mode.key, modeCode, mode.name);
        } else if (StrUtil.isNotBlank(modeCode)) {
            setOperation(out, "A4_UNKNOWN", modeCode, "未知A4开锁模式");
        } else {
            setOperation(out, "A4_UNLOCK", null, "下发开锁");
        }
        // A4 没有 B1/B5 物理动作码；物理动作展示由 ensurePhysicalAction 补成“XX触发开锁”，且不携带 A4 功能码。
    }

    /**
     * 补齐页面的物理动作展示。
     *
     * <p>重点：这里补的是“展示语义”，不是跨协议复用十六进制码。</p>
     * <ul>
     *     <li>B1/B5：decodePhysicalRecord 已经填入真实动作码，原值保持不动；</li>
     *     <li>A4：根据已经解出的 A4 操作模式显示蓝牙/凭证/干接点触发开锁，不填 physicalActionCode；</li>
     *     <li>其余指令：统一显示非物理动作，不伪造 FF 等协议码。</li>
     * </ul>
     */
    private static void ensurePhysicalAction(DecodeResult out, LogDO log, String cmd, String text) {
        if (out == null || StrUtil.isNotBlank(out.getPhysicalActionModeName())) {
            return;
        }

        if ("A4".equals(cmd)) {
            String operation = StrUtil.nullToEmpty(out.getOperationMode());
            if (containsAny(operation, "DRY_CONTACT") || isBeancommSmallA4(log, out.getRawHex(), text)) {
                setDerivedPhysicalAction(out, "DRY_CONTACT_UNLOCK_TRIGGER", "干接点触发开锁");
            } else if (containsAny(operation, "A4_BLE")) {
                setDerivedPhysicalAction(out, "BLUETOOTH_UNLOCK_TRIGGER", "蓝牙触发开锁");
            } else if (containsAny(operation, "CUSTOMER_CARD", "FLOOR", "BUILDING", "ALL_PASS", "SUITE")) {
                setDerivedPhysicalAction(out, "CREDENTIAL_UNLOCK_TRIGGER", "凭证触发开锁");
            } else if (containsAny(log == null ? null : log.getPlatformSource(), "C_CLIENT", "B_CLIENT", "小程序")
                    || containsAny(log == null ? null : log.getLogScene(), "B_CLIENT")
                    || containsAny(text, "手机蓝牙", "C端小程序", "B端小程序", "蓝牙开锁")) {
                setDerivedPhysicalAction(out, "BLUETOOTH_UNLOCK_TRIGGER", "蓝牙触发开锁");
            } else {
                setDerivedPhysicalAction(out, "UNLOCK_TRIGGER", "触发开锁");
            }
            return;
        }

        setDerivedPhysicalAction(out, "NON_PHYSICAL_ACTION", "非物理动作");
    }

    private static void setDerivedPhysicalAction(DecodeResult out, String mode, String name) {
        out.setPhysicalActionMode(mode);
        // 派生展示没有对应的 B1/B5 物理动作协议码，必须保持为空，避免与 A4 功能码混淆。
        out.setPhysicalActionCode(null);
        out.setPhysicalActionModeName(name);
    }

    private static boolean isRcuRelatedLog(LogDO log, String text) {
        return containsAny(log == null ? null : log.getPlatformSource(), "BEANCOMM", "RCU", "ADMIN_RCU", "C_CLIENT_RCU")
                || containsAny(log == null ? null : log.getLogScene(), "BEANCOMM")
                || containsAny(log == null ? null : log.getSource(), "RCU")
                || containsAny(text, "已匹配RCU下发A4", "RCU上报", "后台RCU", "C端RCU", "RCU网关");
    }

    private static boolean isBeancommSmallA4(LogDO log, String rawHex, String text) {
        if (isHex(rawHex) && rawHex.length() == 20) {
            return true;
        }
        return containsAny(log == null ? null : log.getPlatformSource(), "BEANCOMM", "RCU", "翼数")
                || containsAny(text, "RCU网关", "翼数网关", "翼数平台", "干接点小指令");
    }

    private static void decodeFunctionMode(DecodeResult out,
                                           LogDO log,
                                           String rawHex,
                                           String text,
                                           Map<String, CodeName> mapping,
                                           String modeCode,
                                           String fallbackName) {
        CodeName mode = mapping.get(modeCode);
        if (mode != null) {
            setOperation(out, mode.key, modeCode, mode.name);
        } else if (StrUtil.isNotBlank(modeCode)) {
            setOperation(out, "UNKNOWN_FUNCTION_MODE", modeCode, "未知功能模式");
        } else {
            setOperation(out, "FUNCTION_OPERATION", null, fallbackName);
        }
    }

    private static void decodeFallback(DecodeResult out, LogDO log, String text) {
        if (containsAny(text, "干接点开锁")) {
            setOperation(out, "DRY_CONTACT_UNLOCK", null, "干接点开锁");
        } else if (containsAny(text, "蓝牙开锁")) {
            setOperation(out, "BLUETOOTH_UNLOCK", null, "蓝牙开锁");
        } else if (containsAny(text, "扫码开锁", "二维码开锁")) {
            setOperation(out, "QRCODE_UNLOCK", null, "扫码开锁");
        } else if (containsAny(text, "密码开锁", "密码按键")) {
            setOperation(out, "PASSWORD_UNLOCK", null, "密码开锁");
        } else if (containsAny(text, "对时")) {
            setOperation(out, "A0_TIME_SYNC", null, "门锁对时");
        } else {
            // 平台来源、数据通道和协议操作是三个字段；未知协议不能再把 source 冒充操作模式。
            setOperation(out, "UNKNOWN_OPERATION", null, "未知操作模式");
        }
    }

    private static String resolveA4ModeCode(LogDO log, String rawHex, String text) {
        String functionMode = normalizeHexByte(log.getFunctionMode());
        if (A4_FUNCTION_MODES.containsKey(functionMode)) {
            return functionMode;
        }
        if (isHex(rawHex)) {
            // BLE 完整 A4：20B，功能模式位于 byte15（HEX 30~32）。
            if (rawHex.length() >= 40) {
                String fullMode = safeSubstring(rawHex, 30, 32);
                if (A4_FUNCTION_MODES.containsKey(fullMode)) return fullMode;
            }
            // 翼数网关 A4 小指令：10B，功能模式位于 byte8（HEX 16~18）。
            if (rawHex.length() >= 20) {
                String compactMode = safeSubstring(rawHex, 16, 18);
                if (A4_FUNCTION_MODES.containsKey(compactMode)) return compactMode;
            }
        }
        return firstNotBlank(extractCode(OPERATION_CODE_PATTERN, text), a4ModeCodeFromText(text));
    }

    private static String resolveA1ModeCode(LogDO log, String rawHex, String text) {
        String mode = normalizeHexByte(log.getFunctionMode());
        if (A1_FUNCTION_MODES.containsKey(mode)) return mode;
        if (isHex(rawHex) && rawHex.length() >= 18) {
            mode = safeSubstring(rawHex, 16, 18);
            if (A1_FUNCTION_MODES.containsKey(mode)) return mode;
        }
        return extractCode(OPERATION_CODE_PATTERN, text);
    }

    private static String resolveA2ModeCode(LogDO log, String rawHex, String text) {
        String mode = normalizeHexByte(log.getFunctionMode());
        if (A2_SETTING_MODES.containsKey(mode)) return mode;
        if (isHex(rawHex)) {
            // BLE A2 是 19B，模式位于 byte8；翼数 A2 小指令是 10B，模式位于 byte4。
            if (rawHex.length() >= 38) {
                mode = safeSubstring(rawHex, 16, 18);
                if (A2_SETTING_MODES.containsKey(mode)) return mode;
            } else if (rawHex.length() >= 20) {
                mode = safeSubstring(rawHex, 8, 10);
                if (A2_SETTING_MODES.containsKey(mode)) return mode;
            }
        }
        return extractCode(OPERATION_CODE_PATTERN, text);
    }

    private static String a4ModeCodeFromText(String text) {
        // 文本兜底必须按完整语义匹配，不能仅凭“普通权限/应急权限”判断为干接点，
        // 否则 BLE、房卡、楼层卡、楼栋卡、通卡、套房卡都会被误判。
        if (containsAny(text, "蓝牙应急权限", "蓝牙开应急权限")) return "01";
        if (containsAny(text, "蓝牙普通权限", "蓝牙开普通权限")) return "02";
        if (containsAny(text, "客户卡单开应急权限")) return "03";
        if (containsAny(text, "客户卡单开普通权限")) return "04";
        if (containsAny(text, "楼层普通权限")) return "05";
        if (containsAny(text, "楼层应急权限")) return "06";
        if (containsAny(text, "楼栋普通权限")) return "07";
        if (containsAny(text, "楼栋应急权限")) return "08";
        if (containsAny(text, "全通应急权限")) return "09";
        if (containsAny(text, "全通普通权限")) return "0A";
        if (containsAny(text, "套房普通权限")) return "0B";
        if (containsAny(text, "套房应急权限")) return "0C";
        if (containsAny(text, "干接点普通权限", "干接点普通开锁", "干接点普通")) return "0D";
        if (containsAny(text, "干接点应急权限", "干接点应急开锁", "干接点应急")) return "0E";
        return null;
    }

    private static void applyResultStatus(DecodeResult out, Integer type, String code, String name, String commandCode) {
        String normalizedCode = normalizeHexByte(code);
        if ("01".equals(normalizedCode) || "02".equals(normalizedCode) || "03".equals(normalizedCode)) {
            setStatus(out, "SUCCESS", "成功", "success");
            return;
        }
        if (StrUtil.isNotBlank(normalizedCode) && EXECUTE_RESULTS.containsKey(normalizedCode)) {
            setStatus(out, "FAIL", "失败", "danger");
            return;
        }
        if (containsAny(name, "成功", "success")) {
            setStatus(out, "SUCCESS", "成功", "success");
            return;
        }
        if (containsAny(name, "失败", "错误", "过期", "不存在", "未激活", "不可", "没有找到")) {
            setStatus(out, "FAIL", "失败", "danger");
            return;
        }
        if ("B2".equals(commandCode) || "B3".equals(commandCode)) {
            setStatus(out, "NOT_APPLICABLE", "不适用", "info");
            return;
        }
        if (type != null && type.intValue() == 1) {
            setStatus(out, "PENDING", "待设备回包", "warning");
            return;
        }
        setStatus(out, "UNKNOWN", "未知", "info");
    }

    private static void setStatus(DecodeResult out, String status, String name, String tag) {
        out.setResultStatus(status);
        out.setResultStatusName(name);
        out.setResultTagType(tag);
    }

    private static void setOperation(DecodeResult out, String key, String code, String name) {
        out.setOperationMode(key);
        out.setOperationModeCode(normalizeHexByte(code));
        out.setOperationModeName(name);
    }

    public static String extractRawHex(LogDO log) {
        if (log == null) return null;
        // content 在历史数据中经常只是 B1 的 4B 内容段，而 contentStr/description 才包含完整报文。
        // 因此不能“找到第一个就返回”，应从所有候选中选择最长且最像完整协议包的 HEX。
        String[] candidates = new String[]{log.getContentStr(), log.getDescription(), log.getSendCmd(), log.getContent()};
        String command = normalizeCommand(log.getCmd());
        // 旧日志可能同时保留实际回包和原下发指令，type=2 时优先取完整回包。
        boolean preferReply = Integer.valueOf(2).equals(log.getType())
                && command != null && command.matches("[AB][0-9A-F]");
        String best = null;
        int bestPriority = -1;
        for (String candidate : candidates) {
            String hex = extractFirstHex(candidate);
            if (StrUtil.isBlank(hex)) continue;
            int priority = preferReply && UnifiedLockLogProtocol.isCompleteReply(hex) ? 2 : 0;
            if (StrUtil.isNotBlank(command) && hex.startsWith(command)) priority++;
            if (priority > bestPriority || (priority == bestPriority && hex.length() > best.length())) {
                best = hex;
                bestPriority = priority;
            }
        }
        return best;
    }

    private static String extractFirstHex(String text) {
        if (StrUtil.isBlank(text)) return null;
        String compact = text.trim()
                .replace("0x", "")
                .replace("0X", "")
                .replaceAll("[\\s:：,，、-]", "");
        if (compact.matches("(?i)^[0-9a-f]{8,}$") && (compact.length() & 1) == 0) {
            return compact.toUpperCase(Locale.ROOT);
        }

        Matcher marked = Pattern.compile("(?i)(?:原始数据|下发指令|payload\\.data|data)\\s*[:：=]\\s*(?:0x)?([0-9a-f]{8,})").matcher(text);
        if (marked.find()) {
            String value = marked.group(1).toUpperCase(Locale.ROOT);
            if ((value.length() & 1) == 0) return value;
        }

        String longest = null;
        Matcher matcher = HEX_PACKET_PATTERN.matcher(text);
        while (matcher.find()) {
            String value = matcher.group(1).toUpperCase(Locale.ROOT);
            if ((value.length() & 1) != 0) continue;
            if (longest == null || value.length() > longest.length()) longest = value;
        }
        return longest;
    }

    private static String resultName(String code) {
        String normalized = normalizeHexByte(code);
        if (StrUtil.isBlank(normalized)) return null;
        String name = EXECUTE_RESULTS.get(normalized);
        return name != null ? name : "未知执行结果";
    }

    private static String dataSourceName(String code) {
        String normalized = normalizeHexByte(code);
        String name = B0_DATA_SOURCES.get(normalized);
        return firstNotBlank(name, StrUtil.isBlank(normalized) ? null : "未知数据来源");
    }

    private static String operationModeFromMap(Map<String, CodeName> map, String code) {
        CodeName codeName = map.get(normalizeHexByte(code));
        return codeName == null ? null : codeName.name;
    }


    private static String physicalCodeFromName(String text) {
        if (StrUtil.isBlank(text)) return null;
        if (StrUtil.containsIgnoreCase(text, "离合延时暂时关闭")) return "0C";
        if (StrUtil.containsIgnoreCase(text, "离合自动关闭")) return "0D";
        for (Map.Entry<String, CodeName> entry : PHYSICAL_ACTIONS.entrySet()) {
            if (StrUtil.containsIgnoreCase(text, entry.getValue().name)) return entry.getKey();
        }
        return null;
    }

    private static String operationCodeFromName(String source) {
        if (StrUtil.isBlank(source)) return null;
        for (Map.Entry<String, CodeName> entry : B1_OPERATION_MODES.entrySet()) {
            if (StrUtil.containsIgnoreCase(source, entry.getValue().name)) return entry.getKey();
        }
        return null;
    }


    private static String resultCodeFromName(String text) {
        if (StrUtil.isBlank(text)) return null;
        for (Map.Entry<String, String> entry : EXECUTE_RESULTS.entrySet()) {
            if (StrUtil.containsIgnoreCase(text, entry.getValue())) return entry.getKey();
        }
        return null;
    }

    private static String dataSourceCodeFromName(String source) {
        if (StrUtil.isBlank(source)) return null;
        for (Map.Entry<String, String> entry : B0_DATA_SOURCES.entrySet()) {
            if (StrUtil.containsIgnoreCase(source, entry.getValue())) return entry.getKey();
        }
        return null;
    }

    private static String normalizeResultText(String text) {
        if (StrUtil.isBlank(text)) return null;
        String normalizedCode = normalizeHexByte(text);
        if (EXECUTE_RESULTS.containsKey(normalizedCode) && text.trim().length() <= 4) {
            return EXECUTE_RESULTS.get(normalizedCode);
        }
        return text.trim();
    }

    private static String commandName(String command) {
        String cmd = normalizeCommand(command);
        if ("A0".equals(cmd)) return "对时A0";
        if ("A1".equals(cmd)) return "功能指令A1";
        if ("A2".equals(cmd)) return "设置指令A2";
        if ("A3".equals(cmd)) return "升级卡A3";
        if ("A4".equals(cmd)) return "开锁A4";
        if ("B0".equals(cmd)) return "执行回调B0";
        if ("B1".equals(cmd)) return "物理记录B1";
        if ("B4".equals(cmd)) return "执行结果B4";
        if ("B5".equals(cmd)) return "物理记录B5";
        return cmd;
    }

    private static boolean isResultPacket(String cmd) {
        return "B0".equals(cmd) || "B1".equals(cmd) || "B4".equals(cmd) || "B5".equals(cmd);
    }

    private static String extractCode(Pattern pattern, String text) {
        if (StrUtil.isBlank(text)) return null;
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? normalizeHexByte(matcher.group(1)) : null;
    }

    private static String normalizeCommand(String value) {
        if (StrUtil.isBlank(value)) return null;
        String clean = value.replace("0x", "").replace("0X", "")
                .replaceAll("[^0-9A-Za-z]", "").toUpperCase(Locale.ROOT);
        return clean.length() >= 2 ? clean.substring(0, 2) : clean;
    }

    private static String normalizeHexByte(String value) {
        if (StrUtil.isBlank(value)) return null;
        String clean = value.replace("0x", "").replace("0X", "")
                .replaceAll("[^0-9A-Fa-f]", "").toUpperCase(Locale.ROOT);
        if (clean.length() != 2) return null;
        return clean;
    }

    private static String safeSubstring(String value, int begin, int end) {
        if (value == null || begin < 0 || end < begin || value.length() < end) return null;
        return value.substring(begin, end).toUpperCase(Locale.ROOT);
    }

    private static boolean isHex(String value) {
        return StrUtil.isNotBlank(value) && value.matches("(?i)^[0-9a-f]+$") && (value.length() & 1) == 0;
    }

    private static boolean isOneOf(String value, String... candidates) {
        if (candidates == null) return false;
        for (String candidate : candidates) {
            if (StrUtil.equalsIgnoreCase(value, candidate)) return true;
        }
        return false;
    }

    private static boolean containsAny(String text, String... keywords) {
        if (StrUtil.isBlank(text) || keywords == null) return false;
        for (String keyword : keywords) {
            if (StrUtil.isNotBlank(keyword) && StrUtil.containsIgnoreCase(text, keyword)) return true;
        }
        return false;
    }

    private static String joinText(String... values) {
        StringBuilder sb = new StringBuilder();
        if (values == null) return "";
        for (String value : values) {
            if (StrUtil.isBlank(value)) continue;
            if (sb.length() > 0) sb.append('，');
            sb.append(value);
        }
        return sb.toString();
    }

    private static String firstNotBlank(String... values) {
        if (values == null) return null;
        for (String value : values) {
            if (StrUtil.isNotBlank(value)) return value;
        }
        return null;
    }

    private static String optionalBracket(String value) {
        return StrUtil.isBlank(value) ? "" : "（" + value + "）";
    }

    private static void put(Map<String, CodeName> map, String code, String key, String name) {
        map.put(code, new CodeName(key, name));
    }

    private static final class CodeName {
        private final String key;
        private final String name;

        private CodeName(String key, String name) {
            this.key = key;
            this.name = name;
        }
    }

    @Data
    public static class DecodeResult {
        /** 实际协议指令头。 */
        private String commandCode;
        /** 完整原始 HEX 报文。 */
        private String rawHex;

        /** 物理动作展示枚举；B1/B5 为真实协议动作，A4/其他报文为派生展示。 */
        private String physicalActionMode;
        /** B1/B5 的真实物理动作协议码；派生展示不填码。 */
        private String physicalActionCode;
        /** 物理动作展示名称。 */
        private String physicalActionModeName;

        /** 业务/协议操作枚举键。 */
        private String operationMode;
        /** 操作模式或功能模式协议码。 */
        private String operationModeCode;
        /** 操作模式名称。 */
        private String operationModeName;

        /** B0 数据来源码。 */
        private String dataSourceCode;
        /** B0 数据来源名称。 */
        private String dataSourceName;

        /** 执行结果协议码。 */
        private String executeResultCode;
        /** 执行结果精确名称。 */
        private String executeResultName;
        /** SUCCESS / FAIL / PENDING / NOT_APPLICABLE / UNKNOWN。 */
        private String resultStatus;
        private String resultStatusName;
        private String resultTagType;
    }
}
