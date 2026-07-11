package com.nexloko.lkl.module.hotel.service.liveorder.convert;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.RoomLockLogPageRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import com.nexloko.lkl.module.hotel.enums.log.LockLogPlatformConstants;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;



/**
 * 门锁日志展示转换器。
 *
 * <p>统一解决三类展示问题：</p>
 * <ul>
 *     <li>C 端小程序 profileapi 蓝牙日志、RCU网关日志、工厂测试日志分别展示平台来源。</li>
 *     <li>下发日志仍用 type=1，上报/回调日志仍用 type=2，但 dataChannel 再细分为 C端蓝牙上传、RCU下发、RCU上报等。</li>
 *     <li>B1/B5 物理动作不再只显示“物理动作”，而是细分到外开门、内开门、钥匙开门、反锁、斜舌、离合等动作。</li>
 * </ul>
 */
public final class LockLogViewConverter {

    /** 小于该年份的设备时间视为无效时间，避免 1970-01-01 08:00:00 展示到页面。 */
    private static final int MIN_VALID_TIME_YEAR = 2020;
    private static final DateTimeFormatter BEIJING_DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Pattern PLAIN_DATE_TIME_PATTERN = Pattern.compile("(\\d{4}[-/]\\d{2}[-/]\\d{2}[ T]\\d{2}:\\d{2}:\\d{2})");
    private static final Pattern EVENT_DATE_TIME_PATTERN = Pattern.compile(
            "(?:发生时间|事件时间|门锁发生时间|utc时间|UTC时间)[:：=]\\s*(\\d{4}[-/]\\d{2}[-/]\\d{2}[ T]\\d{2}:\\d{2}:\\d{2})",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern VALID_UTC_HEX_PATTERN = Pattern.compile("有效期UTC=([0-9A-Fa-f]{8})");
    private static final Pattern A4_PROTOCOL_TEXT_PATTERN = Pattern.compile("[，,]\\s*协议=A4_DRY_CONTACT_OPEN_10", Pattern.CASE_INSENSITIVE);

    private static final long UTC_TO_CHINA_OFFSET_HOURS = 8L;


    private LockLogViewConverter() {
    }

    public static RoomLockLogPageRespVO convert(LogDO log, String roomNo, String roomAlias) {
        RoomLockLogPageRespVO resp = new RoomLockLogPageRespVO();
        if (log == null) {
            return resp;
        }

        resp.setId(log.getId() != null ? log.getId() : log.getMongoId());
        resp.setMongoId(log.getMongoId());
        resp.setStoreId(log.getStoreId());
        resp.setRoomNo(StrUtil.blankToDefault(roomNo, log.getRoom()));
        resp.setRoomAlias(roomAlias);
        resp.setLogRoom(log.getRoom());
        resp.setDeviceId(log.getDeviceId());
        resp.setDeviceMac(log.getDeviceMac());
        resp.setPhone(maskPhone(log.getPhone()));
        resp.setCmd(log.getCmd());
        resp.setCmdName(cmdName(log.getCmd()));
        resp.setMessageId(log.getMessageId());
        resp.setType(log.getType());
        resp.setSource(normalizeDisplayText(log.getSource()));
        resp.setContentStr(normalizeDisplayText(log.getContentStr()));
        resp.setContent(log.getContent());
        resp.setDescription(normalizeDisplayText(maskStoreCodeText(log.getDescription())));
        resp.setExecuteResult(normalizeDisplayText(log.getExecuteResult()));
        resp.setStoreCode(maskStoreCodeText(log.getStoreCode()));
        resp.setCreateTime(log.getCreateTime());

        String rawData = rawData(log);
        String text = joinText(log.getDescription(), log.getExecuteResult(), log.getContentStr(), log.getContent(),
                log.getCmd(), log.getSendCmd(), log.getSource(), log.getPlatformSource(), log.getLogScene());
        String platformSource = platformSource(log, text);
        LocalDateTime initialResponseTime = responseTime(log, null);
        LocalDateTime lockEventTime = lockEventTime(log, rawData, text, initialResponseTime);
        LocalDateTime responseTime = responseTime(log, lockEventTime);
        resp.setResponseTime(responseTime);
        resp.setLockEventTime(lockEventTime);
        resp.setSendCmd(displaySendCommand(log, platformSource));

        String category = category(log, text);
        String actionMode = actionMode(log, text, platformSource);
        String dataChannel = dataChannel(log, text, platformSource);
        String resultStatus = resultStatus(log, text, dataChannel);

        resp.setPlatformSource(platformSource);
        resp.setPlatformSourceName(platformSourceName(platformSource));
        resp.setCategory(category);
        resp.setCategoryName(categoryName(category));
        resp.setActionMode(actionMode);
        resp.setActionModeName(actionModeName(actionMode));
        resp.setDataChannel(dataChannel);
        resp.setDataChannelName(dataChannelName(dataChannel));
        resp.setResultStatus(resultStatus);
        resp.setResultStatusName(resultStatusName(resultStatus));
        resp.setResultTagType(resultTagType(resultStatus));
        resp.setRawData(normalizeDisplayText(maskStoreCodeText(rawData)));
        resp.setDetailText(normalizeDisplayText(maskStoreCodeText(detailText(log, text, rawData))));
        resp.setSummary(normalizeDisplayText(maskStoreCodeText(summary(resp, log, text))));
        return resp;
    }

    public static boolean match(RoomLockLogPageRespVO row,
                                String category,
                                String cmd,
                                String actionMode,
                                String dataChannel,
                                String resultStatus,
                                String deviceMac,
                                String phone,
                                String messageId,
                                String keyword) {
        return match(row, category, cmd, actionMode, dataChannel, null, resultStatus, deviceMac, phone, messageId, keyword);
    }

    public static boolean match(RoomLockLogPageRespVO row,
                                String category,
                                String cmd,
                                String actionMode,
                                String dataChannel,
                                String platformSource,
                                String resultStatus,
                                String deviceMac,
                                String phone,
                                String messageId,
                                String keyword) {
        if (row == null) {
            return false;
        }
        if (notEquals(category, row.getCategory())) return false;
        if (notEquals(cmd, row.getCmd())) return false;
        if (notEquals(actionMode, row.getActionMode())) return false;
        if (notEquals(dataChannel, row.getDataChannel())) return false;
        if (notEquals(platformSource, row.getPlatformSource())) return false;
        if (notEquals(resultStatus, row.getResultStatus())) return false;
        if (!contains(row.getDeviceMac(), deviceMac)) return false;
        if (!contains(row.getPhone(), phone)) return false;
        if (!contains(row.getMessageId(), messageId)) return false;

        String text = joinText(row.getSummary(), row.getDetailText(), row.getRawData(), row.getCmd(), row.getCmdName(),
                row.getMessageId(), row.getDeviceMac(), row.getPhone(), row.getPlatformSourceName(), row.getDataChannelName(), row.getActionModeName());
        return contains(text, keyword);
    }

    private static boolean notEquals(String expected, String actual) {
        return StrUtil.isNotBlank(expected) && !StrUtil.equalsIgnoreCase(StrUtil.trim(expected), StrUtil.trim(actual));
    }

    private static boolean contains(String source, String keyword) {
        if (StrUtil.isBlank(keyword)) {
            return true;
        }
        return StrUtil.containsIgnoreCase(StrUtil.nullToEmpty(source), StrUtil.trim(keyword));
    }

    private static String platformSource(LogDO log, String text) {
        String platform = LockLogPlatformConstants.normalizePlatformSource(
                log.getPlatformSource(), log.getLogScene(), log.getCmd(), log.getSource(), text);
        if (StrUtil.equals(platform, LockLogPlatformConstants.PLATFORM_UNKNOWN)) {
            String cmd = upper(log.getCmd());
            if (isOneOf(cmd, "B4", "B5") || containsAny(text, "翼数", "RCU", "Beancomm", "干接点开锁指令")) {
                return LockLogPlatformConstants.PLATFORM_BEANCOMM;
            }
            if (isOneOf(cmd, "B0", "B1", "B2", "B3") || containsAny(text, "蓝牙上传", "小程序", "profileapi")) {
                return LockLogPlatformConstants.PLATFORM_C_CLIENT;
            }
        }
        return platform;
    }

    private static String platformSourceName(String platformSource) {
        return LockLogPlatformConstants.getPlatformSourceName(platformSource);
    }

    private static String category(LogDO log, String text) {
        String cmd = upper(log.getCmd());
        if (StrUtil.equals(cmd, "A0")) return "TIME_SYNC";
        if (StrUtil.equals(cmd, "A4")) return "OPEN_LOCK";
        if (StrUtil.equals(cmd, "B1") || StrUtil.equals(cmd, "B5")) return "PHYSICAL";
        if (StrUtil.equals(cmd, "B2") || StrUtil.equals(cmd, "B3")) return "CONFIG";
        if (StrUtil.equals(cmd, "B0") || StrUtil.equals(cmd, "B4")) return "CALLBACK";
        if (log.getType() != null && log.getType() == 1) return "SEND";
        if (log.getType() != null && log.getType() == 2) return "CALLBACK";
        if (containsAny(text, "物理动作", "物理操作")) return "PHYSICAL";
        if (containsAny(text, "开锁")) return "OPEN_LOCK";
        if (containsAny(text, "对时")) return "TIME_SYNC";
        return "OTHER";
    }

    private static String actionMode(LogDO log, String text, String platformSource) {
        String cmd = upper(log.getCmd());
        String functionMode = upper(log.getFunctionMode());

        // 先处理真正的物理动作码，B1/B5 都复用这套定义。
        String physicalAction = physicalActionMode(functionMode, text);
        if (StrUtil.isNotBlank(physicalAction)) {
            return physicalAction;
        }

        if (StrUtil.equals(platformSource, LockLogPlatformConstants.PLATFORM_BEANCOMM) && StrUtil.equals(cmd, "A4")) {
            if (StrUtil.equals(functionMode, "0E") || containsAny(text, "应急开门", "应急权限")) {
                return "BEANCOMM_DRY_CONTACT_EMERGENCY_UNLOCK";
            }
            if (StrUtil.equals(functionMode, "0D") || containsAny(text, "普通开门", "普通权限", "干接点普通")) {
                return "BEANCOMM_DRY_CONTACT_NORMAL_UNLOCK";
            }
            return "DRY_CONTACT_UNLOCK";
        }
        if (containsAny(text, "干接点开锁", "干接点普通", "干接点应急")) return "DRY_CONTACT_UNLOCK";
        if (containsAny(text, "蓝牙开锁")) return "BLUETOOTH_UNLOCK";
        if (containsAny(text, "扫码开锁", "二维码")) return "QRCODE_UNLOCK";
        if (containsAny(text, "密码按键开锁", "密码开锁")) return "PASSWORD_UNLOCK";
        if (containsAny(text, "客户卡刷卡", "房卡")) return "CARD_UNLOCK";
        if (StrUtil.equals(cmd, "A4")) return "REMOTE_UNLOCK";
        if (StrUtil.equals(cmd, "A0") || containsAny(text, "对时")) return "TIME_SYNC";
        return "OTHER";
    }

    private static String physicalActionMode(String functionMode, String text) {
        if (containsAny(text, "外开门")) return "OUTSIDE_OPEN";
        if (containsAny(text, "内开门")) return "INSIDE_OPEN";
        if (containsAny(text, "钥匙开门")) return "KEY_OPEN";
        if (containsAny(text, "关门成功")) return "DOOR_CLOSE_SUCCESS";
        if (containsAny(text, "反锁开启")) return "ANTI_LOCK_OPEN";
        if (containsAny(text, "反锁关闭")) return "ANTI_LOCK_CLOSE";
        if (containsAny(text, "斜舌出")) return "LATCH_OUT";
        if (containsAny(text, "斜舌进去", "斜舌进")) return "LATCH_IN";
        if (containsAny(text, "低于40%电量报警")) return "LOW_POWER_40_ALARM";
        if (containsAny(text, "低于20%电量报警")) return "LOW_POWER_20_ALARM";
        if (containsAny(text, "低电量", "电量报警")) return "LOW_POWER_ALARM";
        if (containsAny(text, "假锁预警")) return "FAKE_LOCK_ALARM";
        if (containsAny(text, "离合延时关闭")) return "CLUTCH_DELAY_CLOSE";
        if (containsAny(text, "离合自动关闭")) return "CLUTCH_AUTO_CLOSE";
        if (containsAny(text, "离合电机开启", "电机开启")) return "CLUTCH_OPEN";
        if (containsAny(text, "非物理动作")) return "NON_PHYSICAL_ACTION";

        if (StrUtil.isBlank(functionMode)) {
            return null;
        }
        switch (functionMode) {
            case "01": return "OUTSIDE_OPEN";
            case "02": return "INSIDE_OPEN";
            case "03": return "KEY_OPEN";
            case "04": return "DOOR_CLOSE_SUCCESS";
            case "05": return "ANTI_LOCK_OPEN";
            case "06": return "ANTI_LOCK_CLOSE";
            case "07": return "LATCH_OUT";
            case "08": return "LATCH_IN";
            case "09": return "LOW_POWER_40_ALARM";
            case "0A": return "LOW_POWER_20_ALARM";
            case "0B": return "FAKE_LOCK_ALARM";
            case "0C": return "CLUTCH_DELAY_CLOSE";
            case "0D": return "CLUTCH_AUTO_CLOSE";
            case "0E": return "CLUTCH_OPEN";
            case "FF": return "NON_PHYSICAL_ACTION";
            default: return null;
        }
    }

    private static String dataChannel(LogDO log, String text, String platformSource) {
        String cmd = upper(log.getCmd());
        if (StrUtil.equals(platformSource, LockLogPlatformConstants.PLATFORM_BEANCOMM)) {
            if (log.getType() != null && log.getType() == 1) return "BEANCOMM_SEND";
            if (isOneOf(cmd, "B4", "B5") || log.getType() != null && log.getType() == 2) return "BEANCOMM_CALLBACK";
        }
        if (StrUtil.equals(platformSource, LockLogPlatformConstants.PLATFORM_C_CLIENT)
                || StrUtil.equals(platformSource, LockLogPlatformConstants.PLATFORM_FACTORY_TEST)) {
            if (log.getType() != null && log.getType() == 1) return "C_CLIENT_SEND";
            if (containsAny(text, "蓝牙上传") || isOneOf(cmd, "B0", "B1", "B2", "B3")) return "C_CLIENT_UPLOAD";
        }
        if (containsAny(text, "蓝牙上传") || isOneOf(cmd, "B1", "B2", "B3")) return "BLUETOOTH_UPLOAD";
        if (StrUtil.equals(cmd, "B0") || (log.getType() != null && log.getType() == 2)) return "DEVICE_CALLBACK";
        if (isOneOf(cmd, "A0", "A4") || (log.getType() != null && log.getType() == 1)) return "BACKEND_SEND";
        return "UNKNOWN";
    }

    private static String resultStatus(LogDO log, String text, String dataChannel) {
        if (isOneOf(dataChannel, "BACKEND_SEND", "BEANCOMM_SEND", "C_CLIENT_SEND")) {
            return "NONE";
        }

        String executeResult = StrUtil.nullToEmpty(log.getExecuteResult());
        if (containsAny(executeResult, "成功", "success", "SUCCESS", "true", "1")) return "SUCCESS";
        if (containsAny(executeResult, "失败", "fail", "FAIL", "false", "0", "错误", "异常")) return "FAIL";
        if (containsAny(text, "执行成功", "成功", "success")) return "SUCCESS";
        if (containsAny(text, "执行失败", "失败", "错误", "异常", "fail")) return "FAIL";
        return "UNKNOWN";
    }

    private static String summary(RoomLockLogPageRespVO resp, LogDO log, String text) {
        if (StrUtil.isNotBlank(log.getDescription())) {
            return shortText(log.getDescription(), 120);
        }
        StringBuilder sb = new StringBuilder();
        append(sb, resp.getPlatformSourceName());
        append(sb, resp.getCategoryName());
        append(sb, resp.getActionModeName());
        append(sb, resp.getResultStatusName());
        if (StrUtil.isNotBlank(log.getMessageId())) append(sb, "消息ID：" + log.getMessageId());
        if (StrUtil.isNotBlank(log.getContentStr())) append(sb, "原始数据：" + shortText(log.getContentStr(), 48));
        else if (StrUtil.isNotBlank(log.getContent())) append(sb, "内容：" + shortText(log.getContent(), 48));
        else if (StrUtil.isNotBlank(text)) append(sb, shortText(text, 80));
        return sb.length() == 0 ? "--" : sb.toString();
    }

    private static String detailText(LogDO log, String text, String rawData) {
        if (StrUtil.isNotBlank(log.getDescription())) return log.getDescription();
        if (StrUtil.isNotBlank(text)) return text;
        return rawData;
    }

    private static String cmdName(String cmd) {
        String value = upper(cmd);
        if (StrUtil.equals(value, "A0")) return "对时 A0";
        if (StrUtil.equals(value, "A4")) return "开锁 A4";
        if (StrUtil.equals(value, "B0")) return "执行回调 B0";
        if (StrUtil.equals(value, "B1")) return "物理记录 B1";
        if (StrUtil.equals(value, "B2")) return "配置上传 B2";
        if (StrUtil.equals(value, "B3")) return "凭证上传 B3";
        if (StrUtil.equals(value, "B4")) return "执行结果 B4";
        if (StrUtil.equals(value, "B5")) return "物理记录 B5";
        if (StrUtil.equalsIgnoreCase(cmd, "broadcast")) return "广播";
        return StrUtil.blankToDefault(cmd, "--");
    }

    private static String categoryName(String category) {
        if (StrUtil.equals(category, "SEND")) return "后台下发";
        if (StrUtil.equals(category, "CALLBACK")) return "设备回调";
        if (StrUtil.equals(category, "TIME_SYNC")) return "对时";
        if (StrUtil.equals(category, "OPEN_LOCK")) return "开锁";
        if (StrUtil.equals(category, "PHYSICAL")) return "物理动作";
        if (StrUtil.equals(category, "CONFIG")) return "配置信息";
        return "其它";
    }

    private static String actionModeName(String actionMode) {
        if (StrUtil.equals(actionMode, "OUTSIDE_OPEN")) return "外开门";
        if (StrUtil.equals(actionMode, "INSIDE_OPEN")) return "内开门";
        if (StrUtil.equals(actionMode, "KEY_OPEN")) return "钥匙开门";
        if (StrUtil.equals(actionMode, "DOOR_CLOSE_SUCCESS")) return "关门成功";
        if (StrUtil.equals(actionMode, "ANTI_LOCK_OPEN")) return "反锁开启";
        if (StrUtil.equals(actionMode, "ANTI_LOCK_CLOSE")) return "反锁关闭";
        if (StrUtil.equals(actionMode, "LATCH_OUT")) return "斜舌出";
        if (StrUtil.equals(actionMode, "LATCH_IN")) return "斜舌进去";
        if (StrUtil.equals(actionMode, "LOW_POWER_40_ALARM")) return "低于40%电量报警";
        if (StrUtil.equals(actionMode, "LOW_POWER_20_ALARM")) return "低于20%电量报警";
        if (StrUtil.equals(actionMode, "LOW_POWER_ALARM")) return "低电量报警";
        if (StrUtil.equals(actionMode, "FAKE_LOCK_ALARM")) return "假锁预警";
        if (StrUtil.equals(actionMode, "CLUTCH_OPEN")) return "离合电机开启";
        if (StrUtil.equals(actionMode, "CLUTCH_DELAY_CLOSE")) return "离合延时关闭";
        if (StrUtil.equals(actionMode, "CLUTCH_AUTO_CLOSE")) return "离合自动关闭";
        if (StrUtil.equals(actionMode, "BEANCOMM_DRY_CONTACT_NORMAL_UNLOCK")) return "RCU普通干接点开锁";
        if (StrUtil.equals(actionMode, "BEANCOMM_DRY_CONTACT_EMERGENCY_UNLOCK")) return "RCU应急干接点开锁";
        if (StrUtil.equals(actionMode, "DRY_CONTACT_UNLOCK")) return "干接点开锁";
        if (StrUtil.equals(actionMode, "BLUETOOTH_UNLOCK")) return "蓝牙开锁";
        if (StrUtil.equals(actionMode, "REMOTE_UNLOCK")) return "下发开锁";
        if (StrUtil.equals(actionMode, "QRCODE_UNLOCK")) return "扫码开锁";
        if (StrUtil.equals(actionMode, "PASSWORD_UNLOCK")) return "密码开锁";
        if (StrUtil.equals(actionMode, "CARD_UNLOCK")) return "房卡开锁";
        if (StrUtil.equals(actionMode, "TIME_SYNC")) return "门锁对时";
        if (StrUtil.equals(actionMode, "NON_PHYSICAL_ACTION")) return "非物理动作";
        return "其它";
    }

    private static String dataChannelName(String dataChannel) {
        if (StrUtil.equals(dataChannel, "BACKEND_SEND")) return "后台下发";
        if (StrUtil.equals(dataChannel, "BLUETOOTH_UPLOAD")) return "蓝牙上传";
        if (StrUtil.equals(dataChannel, "DEVICE_CALLBACK")) return "设备回调";
        if (StrUtil.equals(dataChannel, "BEANCOMM_SEND")) return "RCU下发";
        if (StrUtil.equals(dataChannel, "BEANCOMM_CALLBACK")) return "RCU上报";
        if (StrUtil.equals(dataChannel, "C_CLIENT_SEND")) return "C端下发";
        if (StrUtil.equals(dataChannel, "C_CLIENT_UPLOAD")) return "C端蓝牙上传";
        return "未知";
    }

    private static String resultStatusName(String resultStatus) {
        if (StrUtil.equals(resultStatus, "SUCCESS")) return "成功";
        if (StrUtil.equals(resultStatus, "FAIL")) return "失败";
        if (StrUtil.equals(resultStatus, "NONE")) return "无";
        return "未知";
    }

    private static String resultTagType(String resultStatus) {
        if (StrUtil.equals(resultStatus, "SUCCESS")) return "success";
        if (StrUtil.equals(resultStatus, "FAIL")) return "danger";
        return "info";
    }

    private static boolean isOneOf(String value, String... candidates) {
        if (candidates == null) return false;
        for (String candidate : candidates) {
            if (StrUtil.equalsIgnoreCase(value, candidate)) return true;
        }
        return false;
    }

    private static String upper(String value) {
        return StrUtil.nullToEmpty(value).trim().toUpperCase(Locale.ROOT);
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

    private static LocalDateTime firstTime(LocalDateTime... values) {
        if (values == null) return null;
        for (LocalDateTime value : values) {
            if (value != null) return value;
        }
        return null;
    }

    private static LocalDateTime responseTime(LogDO log, LocalDateTime lockEventTime) {
        if (log == null) return null;
        // 响应时间=后台接收/入库时间。不要再优先使用 sendTime，
        // 因为 sendTime 在老数据中经常是门锁事件时间，甚至可能是 1970-01-01 08:00:00。
        LocalDateTime receiveTime = firstValidTime(log.getCreateTime(), log.getUpdateTime(), log.getSendTime());

        // 兼容旧 Mongo / 旧 MySQL 数据：有一批 create_time 是按 UTC 普通字符串落库的，
        // 前端直接展示会比门锁发生时间少 8 小时。
        // 只在“响应时间明显比门锁发生时间少约 8 小时”时补 +8，避免把已经是北京时间的新数据再次加 8 小时。
        if (shouldConvertReceiveUtcToBeijing(receiveTime, lockEventTime)) {
            return receiveTime.plusHours(UTC_TO_CHINA_OFFSET_HOURS);
        }
        return receiveTime;
    }

    private static boolean shouldConvertReceiveUtcToBeijing(LocalDateTime receiveTime, LocalDateTime lockEventTime) {
        if (!isValidTime(receiveTime) || !isValidTime(lockEventTime)) {
            return false;
        }
        long diffSeconds = Duration.between(receiveTime, lockEventTime).getSeconds();
        // UTC 响应时间 -> 北京时间门锁时间，通常会相差 8 小时左右；
        // 这里放宽到 7.5~8.5 小时，兼容设备时钟有几十秒或几分钟误差的情况。
        return diffSeconds >= 7 * 3600 + 30 * 60 && diffSeconds <= 8 * 3600 + 30 * 60;
    }

    private static LocalDateTime lockEventTime(LogDO log, String rawData, String text, LocalDateTime responseTime) {
        if (log == null) return null;
        LocalDateTime eventTime = normalizeEventTimeBeforeResponse(firstValidTime(log.getLockEventTime()), responseTime);
        if (eventTime != null) return eventTime;

        eventTime = normalizeEventTimeBeforeResponse(parseEventTimeFromHex(rawData), responseTime);
        if (eventTime != null) return eventTime;

        eventTime = normalizeEventTimeBeforeResponse(parseEventTimeFromHex(text), responseTime);
        if (eventTime != null) return eventTime;

        // 文本日期只解析真正的发生/事件时间，不解析 A4 的有效期截止时间。
        if (isEventLogCommand(log.getCmd()) || log.getType() != null && log.getType() == 2) {
            eventTime = normalizeEventTimeBeforeResponse(parseEventTimeFromText(text), responseTime);
            if (eventTime != null) return eventTime;
        }

        // 兼容老数据：只有设备回包日志才把 sendTime 作为门锁发生时间兜底；
        // 同时必须过滤 1970 这类无效时间，并保证它不晚于响应时间。
        if (isEventLogCommand(log.getCmd()) || log.getType() != null && log.getType() == 2) {
            return normalizeEventTimeBeforeResponse(firstValidTime(log.getSendTime()), responseTime);
        }

        // C端小程序蓝牙开锁 / 对时 / 激活是下发类日志，没有设备回包 UTC。
        // 页面“门锁发生时间”不能空白，按本次指令触发时间展示：sendTime 优先，响应时间兜底。
        if (log.getType() != null && log.getType() == 1) {
            return normalizeEventTimeBeforeResponse(firstValidTime(log.getSendTime(), responseTime), responseTime);
        }
        return null;
    }

    private static LocalDateTime firstValidTime(LocalDateTime... values) {
        if (values == null) return null;
        for (LocalDateTime value : values) {
            if (isValidTime(value)) return value;
        }
        return null;
    }

    private static boolean isValidTime(LocalDateTime value) {
        return value != null && value.getYear() >= MIN_VALID_TIME_YEAR;
    }

    private static LocalDateTime normalizeEventTimeBeforeResponse(LocalDateTime eventTime, LocalDateTime responseTime) {
        if (!isValidTime(eventTime)) return null;
        if (isValidTime(responseTime) && eventTime.isAfter(responseTime)) {
            long aheadSeconds = Duration.between(responseTime, eventTime).getSeconds();
            // 设备时间比服务器时间快几秒时，页面按服务器响应时间前 1 秒兜底，
            // 避免出现“门锁发生时间晚于响应时间”，同时避免把有效事件时间丢掉。
            if (aheadSeconds >= 0 && aheadSeconds <= 120) {
                return responseTime.minusSeconds(1);
            }
            return null;
        }
        return eventTime;
    }

    private static boolean isEventLogCommand(String cmd) {
        if (StrUtil.isBlank(cmd)) return false;
        String value = cmd.trim().toUpperCase(Locale.ROOT);
        return StrUtil.equals(value, "B0") || StrUtil.equals(value, "B1") || StrUtil.equals(value, "B4")
                || StrUtil.equals(value, "B5") || StrUtil.equals(value, "BROADCAST") || value.contains("物理记录");
    }

    private static LocalDateTime parseEventTimeFromText(String text) {
        if (StrUtil.isBlank(text)) return null;
        Matcher eventMatcher = EVENT_DATE_TIME_PATTERN.matcher(text);
        while (eventMatcher.find()) {
            LocalDateTime parsed = parsePlainDateTime(eventMatcher.group(1));
            if (isValidTime(parsed)) {
                return parsed;
            }
        }
        if (containsAny(text, "有效期", "截止时间", "validUtc")) {
            return null;
        }
        Matcher matcher = PLAIN_DATE_TIME_PATTERN.matcher(text);
        while (matcher.find()) {
            LocalDateTime parsed = parsePlainDateTime(matcher.group(1));
            if (isValidTime(parsed)) {
                return parsed;
            }
        }
        return null;
    }

    private static LocalDateTime parsePlainDateTime(String value) {
        if (StrUtil.isBlank(value)) return null;
        try {
            return LocalDateTime.parse(value.replace('/', '-').replace('T', ' '), BEIJING_DATE_TIME_FORMATTER);
        } catch (Exception ex) {
            return null;
        }
    }

    private static LocalDateTime parseEventTimeFromHex(String text) {
        String utcHex = extractEventUtcHex(text);
        if (StrUtil.isBlank(utcHex)) return null;
        try {
            long second = Long.parseUnsignedLong(utcHex, 16);
            if (second <= 0) return null;
            LocalDateTime beijingTime = LocalDateTime.ofInstant(Instant.ofEpochSecond(second), ZoneOffset.ofHours(8));
            return isValidTime(beijingTime) ? beijingTime : null;
        } catch (Exception ex) {
            return null;
        }
    }

    private static String extractEventUtcHex(String text) {
        if (StrUtil.isBlank(text)) return null;
        String clean = text.trim()
                .replace("0x", "")
                .replace("0X", "")
                .replace(" ", "")
                .replace(":", "")
                .replace("-", "")
                .toUpperCase(Locale.ROOT);
        Matcher matcher = Pattern.compile("[0-9A-F]{20,}").matcher(clean);
        while (matcher.find()) {
            String hex = matcher.group();
            String utcHex = eventUtcHexByPacket(hex);
            if (StrUtil.isNotBlank(utcHex)) {
                return utcHex;
            }
        }
        return null;
    }

    private static String eventUtcHexByPacket(String hex) {
        if (StrUtil.isBlank(hex)) return null;
        if (hex.startsWith("B0") && hex.length() >= 26) return hex.substring(18, 26);
        if ((hex.startsWith("B1") || hex.startsWith("B5")) && hex.length() >= 10) return hex.substring(2, 10);
        if (hex.startsWith("B4") && hex.length() >= 22) return hex.substring(14, 22);
        if ((hex.startsWith("0000") || hex.startsWith("0001")) && hex.length() >= 38) return hex.substring(30, 38);
        return null;
    }

    private static void append(StringBuilder sb, String value) {
        if (StrUtil.isBlank(value)) return;
        if (sb.length() > 0) sb.append("，");
        sb.append(value);
    }

    private static String shortText(String text, int maxLength) {
        if (StrUtil.isBlank(text)) return text;
        String value = text.trim();
        if (value.length() <= maxLength) return value;
        return value.substring(0, Math.max(maxLength, 1)) + "...";
    }

    private static String rawData(LogDO log) {
        if (log == null) return null;
        String content = StrUtil.trimToNull(log.getContent());
        String sendCmd = StrUtil.trimToNull(log.getSendCmd());
        String contentStr = StrUtil.trimToNull(log.getContentStr());
        String description = StrUtil.trimToNull(log.getDescription());

        String contentHex = extractFirstHex(content);
        if (StrUtil.isNotBlank(contentHex)) return contentHex;

        String sendCmdHex = extractFirstHex(sendCmd);
        if (StrUtil.isNotBlank(sendCmdHex) && !StrUtil.equalsIgnoreCase(sendCmdHex, ACTION_PASSTHROUGH_TEXT())) {
            return sendCmdHex;
        }

        String contentStrHex = extractFirstHex(contentStr);
        if (StrUtil.isNotBlank(contentStrHex)) return contentStrHex;

        String descriptionHex = extractFirstHex(description);
        if (StrUtil.isNotBlank(descriptionHex)) return descriptionHex;

        return firstNotBlank(content, contentStr, sendCmd, description);
    }

    private static String displaySendCommand(LogDO log, String platformSource) {
        if (log == null) return null;
        String sendCmd = StrUtil.trimToNull(log.getSendCmd());
        if (StrUtil.equals(platformSource, LockLogPlatformConstants.PLATFORM_BEANCOMM)
                && StrUtil.equalsIgnoreCase(log.getCmd(), "A4")) {
            String realCommand = firstNotBlank(
                    extractFirstHex(log.getContent()),
                    extractFirstHex(log.getContentStr()),
                    extractFirstHex(log.getDescription()),
                    extractFirstHex(sendCmd));
            if (StrUtil.isNotBlank(realCommand)) {
                return realCommand;
            }
        }
        if (StrUtil.equalsIgnoreCase(sendCmd, ACTION_PASSTHROUGH_TEXT())) {
            String realCommand = firstNotBlank(extractFirstHex(log.getContent()), extractFirstHex(log.getContentStr()), extractFirstHex(log.getDescription()));
            return StrUtil.blankToDefault(realCommand, sendCmd);
        }
        return sendCmd;
    }

    private static String ACTION_PASSTHROUGH_TEXT() {
        return "passthrough";
    }

    private static String extractFirstHex(String text) {
        if (StrUtil.isBlank(text)) return null;
        Matcher rawDataMatcher = Pattern.compile("(?:原始数据|data|payload\\.data|下发指令)[:：=]\\s*([0-9A-Fa-f]{8,})").matcher(text);
        if (rawDataMatcher.find()) {
            return rawDataMatcher.group(1).toLowerCase(Locale.ROOT);
        }
        String clean = text.trim()
                .replace("0x", "")
                .replace("0X", "")
                .replace(" ", "")
                .replace(":", "")
                .replace("-", "");
        if (clean.matches("(?i)^[0-9a-f]{8,}$") && (clean.length() & 1) == 0) {
            return clean.toLowerCase(Locale.ROOT);
        }
        return null;
    }

    private static String normalizeDisplayText(String text) {
        if (StrUtil.isBlank(text)) return text;
        String value = text;
        value = value.replace("后台翼数开放平台", "RCU网关");
        value = value.replace("翼数平台", "RCU网关");
        value = value.replace("翼数下发", "RCU下发");
        value = value.replace("翼数上报", "RCU上报");
        value = value.replace("翼数普通", "RCU普通");
        value = value.replace("翼数应急", "RCU应急");
        value = A4_PROTOCOL_TEXT_PATTERN.matcher(value).replaceAll("");
        value = replaceValidUtcHex(value);
        return value;
    }

    private static String replaceValidUtcHex(String text) {
        Matcher matcher = VALID_UTC_HEX_PATTERN.matcher(text);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            String replacement = "有效期=" + utcHexToBeijingText(matcher.group(1));
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private static String utcHexToBeijingText(String utcHex) {
        if (StrUtil.isBlank(utcHex)) return "-";
        try {
            long second = Long.parseUnsignedLong(utcHex, 16);
            LocalDateTime beijingTime = LocalDateTime.ofInstant(Instant.ofEpochSecond(second), ZoneOffset.ofHours(8));
            return beijingTime.format(BEIJING_DATE_TIME_FORMATTER);
        } catch (Exception ex) {
            return utcHex;
        }
    }

    private static String maskPhone(String phone) {
        String value = StrUtil.trimToNull(phone);
        if (StrUtil.isBlank(value)) return value;
        if (value.contains("****")) return value;
        if (value.length() >= 11) return value.substring(0, 3) + "****" + value.substring(value.length() - 4);
        return value;
    }

    private static String maskStoreCodeText(String text) {
        if (StrUtil.isBlank(text)) return text;
        return text.replaceAll("(?i)(店标识[:：]?\\s*)([0-9A-Za-z]{2})[0-9A-Za-z*]{3,}([0-9A-Za-z]{2})", "$1$2******$3");
    }
}
