package com.nexloko.lkl.module.hotel.service.liveorder.convert;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.RoomLockLogPageRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;

import java.time.LocalDateTime;
import java.util.Locale;

/**
 * 门锁日志展示转换器。
 *
 * <p>目标：</p>
 * <ul>
 *     <li>把原本很长、很难看懂的 description/contentStr 转成前端可直接展示的分类、动作、结果、摘要。</li>
 *     <li>房号固定使用 MySQL h_room.num，不使用 lock_log.room，也不使用房间别名。</li>
 *     <li>老数据字段不统一时，尽量兼容 contentStr/content/description/executeResult/source。</li>
 * </ul>
 */
public final class LockLogViewConverter {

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
        resp.setSendCmd(log.getSendCmd());
        resp.setMessageId(log.getMessageId());
        resp.setType(log.getType());
        resp.setSource(log.getSource());
        resp.setContentStr(log.getContentStr());
        resp.setContent(log.getContent());
        resp.setDescription(maskStoreCodeText(log.getDescription()));
        resp.setExecuteResult(log.getExecuteResult());
        resp.setStoreCode(maskStoreCodeText(log.getStoreCode()));
        resp.setCreateTime(log.getCreateTime());
        resp.setResponseTime(firstTime(log.getSendTime(), log.getCreateTime(), log.getUpdateTime()));

        String rawData = firstNotBlank(log.getContentStr(), log.getContent(), log.getSendCmd());
        String text = joinText(log.getDescription(), log.getExecuteResult(), log.getContentStr(), log.getContent(), log.getCmd(), log.getSendCmd(), log.getSource());

        String category = category(log, text);
        String actionMode = actionMode(log, text);
        String dataChannel = dataChannel(log, text);
        String resultStatus = resultStatus(log, text, dataChannel);

        resp.setCategory(category);
        resp.setCategoryName(categoryName(category));
        resp.setActionMode(actionMode);
        resp.setActionModeName(actionModeName(actionMode));
        resp.setDataChannel(dataChannel);
        resp.setDataChannelName(dataChannelName(dataChannel));
        resp.setResultStatus(resultStatus);
        resp.setResultStatusName(resultStatusName(resultStatus));
        resp.setResultTagType(resultTagType(resultStatus));
        resp.setRawData(maskStoreCodeText(rawData));
        resp.setDetailText(maskStoreCodeText(detailText(log, text, rawData)));
        resp.setSummary(maskStoreCodeText(summary(resp, log, text)));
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
        if (row == null) {
            return false;
        }
        if (notEquals(category, row.getCategory())) {
            return false;
        }
        if (notEquals(cmd, row.getCmd())) {
            return false;
        }
        if (notEquals(actionMode, row.getActionMode())) {
            return false;
        }
        if (notEquals(dataChannel, row.getDataChannel())) {
            return false;
        }
        if (notEquals(resultStatus, row.getResultStatus())) {
            return false;
        }
        if (!contains(row.getDeviceMac(), deviceMac)) {
            return false;
        }
        if (!contains(row.getPhone(), phone)) {
            return false;
        }
        if (!contains(row.getMessageId(), messageId)) {
            return false;
        }

        String text = joinText(row.getSummary(), row.getDetailText(), row.getRawData(), row.getCmd(), row.getCmdName(), row.getMessageId(), row.getDeviceMac(), row.getPhone());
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

    private static String category(LogDO log, String text) {
        String cmd = upper(log.getCmd());
        if (StrUtil.equals(cmd, "A0")) {
            return "TIME_SYNC";
        }
        if (StrUtil.equals(cmd, "A4")) {
            return "OPEN_LOCK";
        }
        if (StrUtil.equals(cmd, "B1")) {
            return "PHYSICAL";
        }
        if (StrUtil.equals(cmd, "B2") || StrUtil.equals(cmd, "B3")) {
            return "CONFIG";
        }
        if (StrUtil.equals(cmd, "B0")) {
            return "CALLBACK";
        }
        if (log.getType() != null && log.getType() == 1) {
            return "SEND";
        }
        if (log.getType() != null && log.getType() == 2) {
            return "CALLBACK";
        }
        if (containsAny(text, "物理动作", "物理操作")) {
            return "PHYSICAL";
        }
        if (containsAny(text, "开锁")) {
            return "OPEN_LOCK";
        }
        if (containsAny(text, "对时")) {
            return "TIME_SYNC";
        }
        return "OTHER";
    }

    private static String actionMode(LogDO log, String text) {
        String cmd = upper(log.getCmd());
        if (containsAny(text, "低于40%电量报警", "低电量", "电量报警")) {
            return "LOW_POWER_ALARM";
        }
        if (containsAny(text, "离合延时关闭", "延时关闭电机")) {
            return "CLUTCH_DELAY_CLOSE";
        }
        if (containsAny(text, "离合电机开启", "电机开启")) {
            return "CLUTCH_OPEN";
        }
        if (containsAny(text, "蓝牙开锁")) {
            return "BLUETOOTH_UNLOCK";
        }
        if (StrUtil.equals(cmd, "A4")) {
            return "REMOTE_UNLOCK";
        }
        if (StrUtil.equals(cmd, "A0") || containsAny(text, "对时")) {
            return "TIME_SYNC";
        }
        if (containsAny(text, "非物理动作")) {
            return "NON_PHYSICAL_ACTION";
        }
        if (containsAny(text, "物理动作", "物理操作")) {
            return "PHYSICAL_ACTION";
        }
        return "OTHER";
    }

    private static String dataChannel(LogDO log, String text) {
        String cmd = upper(log.getCmd());
        if (containsAny(text, "蓝牙上传") || isOneOf(cmd, "B1", "B2", "B3")) {
            return "BLUETOOTH_UPLOAD";
        }
        if (StrUtil.equals(cmd, "B0") || (log.getType() != null && log.getType() == 2)) {
            return "DEVICE_CALLBACK";
        }
        if (isOneOf(cmd, "A0", "A4") || (log.getType() != null && log.getType() == 1)) {
            return "BACKEND_SEND";
        }
        return "UNKNOWN";
    }

    private static String resultStatus(LogDO log, String text, String dataChannel) {
        // A0/A4/type=1 这类日志只是“系统生成指令/返回客户端下发”的记录，
        // 它本身没有门锁执行结果。真正执行成功/失败要看后续 B0 回调，
        // 所以前端“结果”统一展示为“无”，避免把“未知”误解成异常。
        if (StrUtil.equals(dataChannel, "BACKEND_SEND")) {
            return "NONE";
        }

        String executeResult = StrUtil.nullToEmpty(log.getExecuteResult());
        if (containsAny(executeResult, "成功", "success", "SUCCESS", "true", "1")) {
            return "SUCCESS";
        }
        if (containsAny(executeResult, "失败", "fail", "FAIL", "false", "0", "错误", "异常")) {
            return "FAIL";
        }
        if (containsAny(text, "执行成功", "成功", "success")) {
            return "SUCCESS";
        }
        if (containsAny(text, "执行失败", "失败", "错误", "异常", "fail")) {
            return "FAIL";
        }
        return "UNKNOWN";
    }

    private static String summary(RoomLockLogPageRespVO resp, LogDO log, String text) {
        if (StrUtil.isNotBlank(log.getDescription())) {
            return shortText(log.getDescription(), 120);
        }
        StringBuilder sb = new StringBuilder();
        append(sb, resp.getCategoryName());
        append(sb, resp.getActionModeName());
        append(sb, resp.getResultStatusName());
        if (StrUtil.isNotBlank(log.getMessageId())) {
            append(sb, "消息ID：" + log.getMessageId());
        }
        if (StrUtil.isNotBlank(log.getContentStr())) {
            append(sb, "原始数据：" + shortText(log.getContentStr(), 48));
        } else if (StrUtil.isNotBlank(log.getContent())) {
            append(sb, "内容：" + shortText(log.getContent(), 48));
        } else if (StrUtil.isNotBlank(text)) {
            append(sb, shortText(text, 80));
        }
        return sb.length() == 0 ? "--" : sb.toString();
    }

    private static String detailText(LogDO log, String text, String rawData) {
        if (StrUtil.isNotBlank(log.getDescription())) {
            return log.getDescription();
        }
        if (StrUtil.isNotBlank(text)) {
            return text;
        }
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
        if (StrUtil.equals(actionMode, "BLUETOOTH_UNLOCK")) return "蓝牙开锁";
        if (StrUtil.equals(actionMode, "REMOTE_UNLOCK")) return "下发开锁";
        if (StrUtil.equals(actionMode, "TIME_SYNC")) return "门锁对时";
        if (StrUtil.equals(actionMode, "LOW_POWER_ALARM")) return "低电量报警";
        if (StrUtil.equals(actionMode, "CLUTCH_OPEN")) return "离合电机开启";
        if (StrUtil.equals(actionMode, "CLUTCH_DELAY_CLOSE")) return "离合延时关闭";
        if (StrUtil.equals(actionMode, "PHYSICAL_ACTION")) return "物理动作";
        if (StrUtil.equals(actionMode, "NON_PHYSICAL_ACTION")) return "非物理动作";
        return "其它";
    }

    private static String dataChannelName(String dataChannel) {
        if (StrUtil.equals(dataChannel, "BACKEND_SEND")) return "后台下发";
        if (StrUtil.equals(dataChannel, "BLUETOOTH_UPLOAD")) return "蓝牙上传";
        if (StrUtil.equals(dataChannel, "DEVICE_CALLBACK")) return "设备回调";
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
        if (StrUtil.equals(resultStatus, "NONE")) return "info";
        return "info";
    }

    private static boolean isOneOf(String value, String... candidates) {
        if (candidates == null) {
            return false;
        }
        for (String candidate : candidates) {
            if (StrUtil.equalsIgnoreCase(value, candidate)) {
                return true;
            }
        }
        return false;
    }

    private static String upper(String value) {
        return StrUtil.nullToEmpty(value).trim().toUpperCase(Locale.ROOT);
    }

    private static boolean containsAny(String text, String... keywords) {
        if (StrUtil.isBlank(text) || keywords == null) {
            return false;
        }
        for (String keyword : keywords) {
            if (StrUtil.isNotBlank(keyword) && StrUtil.containsIgnoreCase(text, keyword)) {
                return true;
            }
        }
        return false;
    }

    private static String joinText(String... values) {
        StringBuilder sb = new StringBuilder();
        if (values == null) {
            return "";
        }
        for (String value : values) {
            if (StrUtil.isBlank(value)) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append('，');
            }
            sb.append(value);
        }
        return sb.toString();
    }

    private static String firstNotBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (StrUtil.isNotBlank(value)) {
                return value;
            }
        }
        return null;
    }

    private static LocalDateTime firstTime(LocalDateTime... values) {
        if (values == null) {
            return null;
        }
        for (LocalDateTime value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static void append(StringBuilder sb, String value) {
        if (StrUtil.isBlank(value)) {
            return;
        }
        if (sb.length() > 0) {
            sb.append("，");
        }
        sb.append(value);
    }

    private static String shortText(String text, int maxLength) {
        if (StrUtil.isBlank(text)) {
            return text;
        }
        String value = text.trim();
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, Math.max(maxLength, 1)) + "...";
    }

    private static String maskPhone(String phone) {
        String value = StrUtil.trimToNull(phone);
        if (StrUtil.isBlank(value)) {
            return value;
        }
        if (value.contains("****")) {
            return value;
        }
        if (value.length() >= 11) {
            return value.substring(0, 3) + "****" + value.substring(value.length() - 4);
        }
        return value;
    }

    private static String maskStoreCodeText(String text) {
        if (StrUtil.isBlank(text)) {
            return text;
        }
        return text.replaceAll("(?i)(店标识[:：]?\\s*)([0-9A-Za-z]{2})[0-9A-Za-z*]{3,}([0-9A-Za-z]{2})", "$1$2******$3");
    }
}
