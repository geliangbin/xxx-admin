package com.nexloko.lkl.module.hotel.service.beancomm;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LogSaveReqVO;
import com.nexloko.lkl.module.hotel.enums.log.LockLogPlatformConstants;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * RCU 干接点开锁 A4 与门锁 B1 物理记录的关联服务。
 *
 * <p>现场验证后，翼数 10B A4 小指令真实执行后，当前链路不一定回 B4；
 * 门锁更稳定会上报 B1 物理记录，其中“操作模式=蓝牙开锁(15)”且“内容=0000 + A4指令序号”。
 * 这里用 B1.content/B1原始数据里的 A4 指令序号反向匹配最近一次 RCU A4 下发，解决两件事：</p>
 *
 * <ul>
 *     <li>后台/小程序 RCU 开锁后，日志不要再展示成“C端蓝牙上传”；</li>
 *     <li>第一次 A4 被设备吞掉时，可以检测不到 B1 执行记录并重发一次 A4。</li>
 * </ul>
 */
@Slf4j
@Service
public class BeancommRcuOpenAckService {

    /** B1 精确关联等待窗口，超过这个时间不再认为是本次 A4 触发。 */
    private static final long EXACT_ACK_EXPIRE_MILLIS = 30_000L;

    /** 物理动作无 A4 序号时，只在 A4 后短窗口内归为 RCU 上报。 */
    private static final long PHYSICAL_NEAR_A4_WINDOW_MILLIS = 8_000L;

    private static final Pattern CONTENT_PATTERN = Pattern.compile("(?:内容|content)[:：=]\\s*([0-9A-Fa-f]{6,8})");
    private static final Pattern RAW_DATA_PATTERN = Pattern.compile("(?:原始数据|rawData|contentStr)[:：=]\\s*([0-9A-Fa-f]{20,})", Pattern.CASE_INSENSITIVE);

    private final Map<String, PendingA4> waitKeyMap = new ConcurrentHashMap<>();
    private final Map<String, PendingA4> exactMessageMap = new ConcurrentHashMap<>();
    private final Map<String, PendingA4> latestRoomMap = new ConcurrentHashMap<>();

    public String registerA4Send(Long storeId,
                                 Long roomId,
                                 String roomNo,
                                 String doorLockMac,
                                 String passthroughMac,
                                 String messageId,
                                 String commandName,
                                 String functionMode,
                                 String commandHex,
                                 String platformSource,
                                 String uploadUser,
                                 String traceId) {
        cleanExpired();

        String normalizedMessageId = normalizeMessageId(messageId);
        String normalizedDoorMac = normalizeMac(doorLockMac);
        String normalizedPassMac = normalizeMac(passthroughMac);
        String normalizedRoomNo = StrUtil.trimToEmpty(roomNo);
        String resolvedPlatformSource = resolveRcuPlatformSource(platformSource);
        String waitKey = buildWaitKey(storeId, roomId, normalizedDoorMac, normalizedMessageId);

        PendingA4 pending = new PendingA4();
        pending.setWaitKey(waitKey);
        pending.setStoreId(storeId);
        pending.setRoomId(roomId);
        pending.setRoomNo(normalizedRoomNo);
        pending.setDoorLockMac(normalizedDoorMac);
        pending.setPassthroughMac(normalizedPassMac);
        pending.setMessageId(normalizedMessageId);
        pending.setCommandName(commandName);
        pending.setFunctionMode(normalizeHexByte(functionMode));
        pending.setCommandHex(cleanHex(commandHex));
        pending.setPlatformSource(resolvedPlatformSource);
        pending.setUploadUser(StrUtil.trimToNull(uploadUser));
        pending.setTraceId(traceId);
        pending.setCreateMillis(System.currentTimeMillis());
        pending.setExpireMillis(pending.getCreateMillis() + EXACT_ACK_EXPIRE_MILLIS);

        waitKeyMap.put(waitKey, pending);
        putExactKeys(pending);
        putRoomKeys(pending);

        log.info("[BeancommRcuOpenAckService][registerA4Send][注册RCU A4等待B1执行记录][waitKey={}, storeId={}, roomId={}, roomNo={}, doorMac={}, passthroughMac={}, messageId={}, commandName={}, functionMode={}, platformSource={}, uploadUser={}, traceId={}, a4={}]",
                waitKey, storeId, roomId, roomNo, normalizedDoorMac, normalizedPassMac,
                normalizedMessageId, commandName, pending.getFunctionMode(), resolvedPlatformSource,
                maskUser(uploadUser), traceId, pending.getCommandHex());
        return waitKey;
    }

    public AckResult awaitA4Ack(String waitKey, long timeoutMillis) {
        if (StrUtil.isBlank(waitKey)) {
            return null;
        }
        PendingA4 pending = waitKeyMap.get(waitKey);
        if (pending == null) {
            return null;
        }
        if (pending.getAckResult() != null) {
            return pending.getAckResult();
        }
        try {
            boolean completed = pending.getLatch().await(Math.max(1L, timeoutMillis), TimeUnit.MILLISECONDS);
            if (!completed) {
                return null;
            }
            return pending.getAckResult();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("[BeancommRcuOpenAckService][awaitA4Ack][等待B1被中断][waitKey={}, messageId={}, error={}]",
                    waitKey, pending.getMessageId(), e.getMessage(), e);
            return null;
        }
    }

    public AckResult getAck(String waitKey) {
        PendingA4 pending = waitKeyMap.get(waitKey);
        return pending == null ? null : pending.getAckResult();
    }

    /**
     * profileapi 仍可能把 RCU 触发的 B1 按 C_CLIENT 上传。这里根据 B1.content / 最近 A4 下发记录纠正来源。
     */
    public AckResult enrichProfilePhysicalLog(LogSaveReqVO reqVO) {
        if (reqVO == null || !isPhysicalRecord(reqVO.getCmd())) {
            return null;
        }
        cleanExpired();

        PendingA4 matched = findMatchedPending(reqVO);
        if (matched == null) {
            return null;
        }

        AckResult result = buildAckResult(matched, reqVO);
        applyRcuSource(reqVO, matched, result);

        if (shouldCompleteAck(reqVO, result)) {
            completePending(matched, result);
        }

        log.info("[BeancommRcuOpenAckService][enrichProfilePhysicalLog][已将profileapi B1纠正为RCU上报][storeId={}, room={}, deviceMac={}, b1MessageId={}, a4MessageId={}, commandName={}, platformSource={}, source={}, completeAck={}, raw={}]",
                reqVO.getStoreId(), reqVO.getRoom(), normalizeMac(reqVO.getDeviceMac()), reqVO.getMessageId(),
                matched.getMessageId(), matched.getCommandName(), matched.getPlatformSource(), reqVO.getSource(),
                shouldCompleteAck(reqVO, result), shortText(reqVO.getContentStr(), 64));
        return result;
    }

    private PendingA4 findMatchedPending(LogSaveReqVO reqVO) {
        String a4MessageId = extractA4MessageIdFromB1(reqVO);
        if (StrUtil.isNotBlank(a4MessageId)) {
            PendingA4 exact = findByExactMessage(reqVO, a4MessageId);
            if (exact != null) {
                return exact;
            }
        }
        return findRecentByRoom(reqVO);
    }

    private PendingA4 findByExactMessage(LogSaveReqVO reqVO, String a4MessageId) {
        List<String> keys = buildPossibleExactKeys(reqVO, a4MessageId);
        for (String key : keys) {
            PendingA4 pending = exactMessageMap.get(key);
            if (pending != null && !isExpired(pending)) {
                return pending;
            }
        }
        return null;
    }

    private PendingA4 findRecentByRoom(LogSaveReqVO reqVO) {
        List<String> keys = buildPossibleRoomKeys(reqVO);
        PendingA4 newest = null;
        long now = System.currentTimeMillis();
        for (String key : keys) {
            PendingA4 pending = latestRoomMap.get(key);
            if (pending == null || isExpired(pending)) {
                continue;
            }
            long age = now - pending.getCreateMillis();
            if (age < 0 || age > PHYSICAL_NEAR_A4_WINDOW_MILLIS) {
                continue;
            }
            if (newest == null || pending.getCreateMillis() > newest.getCreateMillis()) {
                newest = pending;
            }
        }
        return newest;
    }

    private void applyRcuSource(LogSaveReqVO reqVO, PendingA4 matched, AckResult result) {
        reqVO.setLogScene("BEANCOMM_CALLBACK");
        reqVO.setPlatformSource(matched.getPlatformSource());
        reqVO.setSource(resolveRcuUploadSourceText(matched.getPlatformSource()));
        reqVO.setSendCmd(matched.getCommandHex());

        // 关键修复：RCU A4 触发的 B1 物理记录，本身不可靠携带真实门锁 MAC。
        // 如果 profileapi/BLE 上游把 B1 协议体片段误放到 deviceMac（例如 0002C30E0104），
        // 这里必须用 A4 等待上下文里登记的 doorLockMac 覆盖，避免日志列表显示成假 MAC。
        String oldDeviceMac = normalizeMac(reqVO.getDeviceMac());
        if (StrUtil.isNotBlank(matched.getDoorLockMac())) {
            reqVO.setDeviceMac(matched.getDoorLockMac());
            if (result != null) {
                result.setDeviceMac(matched.getDoorLockMac());
            }
        }

        if (StrUtil.isNotBlank(matched.getUploadUser())) {
            reqVO.setPhone(matched.getUploadUser());
        }
        String oldDescription = StrUtil.blankToDefault(reqVO.getDescription(), "");
        String append = "，已匹配RCU下发A4：指令序号=" + matched.getMessageId()
                + "，开门类型=" + StrUtil.blankToDefault(matched.getCommandName(), "-")
                + "，功能模式=" + StrUtil.blankToDefault(matched.getFunctionMode(), "-")
                + "，门锁MAC=" + StrUtil.blankToDefault(matched.getDoorLockMac(), "-")
                + "，原MAC=" + StrUtil.blankToDefault(oldDeviceMac, "-")
                + "，原始上传链路=" + StrUtil.blankToDefault(result == null ? null : result.getOriginalPlatformSource(), "-");
        if (!StrUtil.contains(oldDescription, "已匹配RCU下发A4")) {
            reqVO.setDescription(oldDescription + append);
        }
    }

    private boolean shouldCompleteAck(LogSaveReqVO reqVO, AckResult result) {
        if (result == null) {
            return false;
        }
        if (StrUtil.equalsIgnoreCase(result.getExecuteResultCode(), "01")) {
            if (StrUtil.isNotBlank(result.getMatchedA4MessageId())) {
                return true;
            }
            String physicalCode = firstNotBlank(extractPhysicalCode(reqVO), normalizeHexByte(reqVO.getFunctionMode()));
            return StrUtil.equalsIgnoreCase(physicalCode, "0E");
        }
        return false;
    }

    private void completePending(PendingA4 pending, AckResult result) {
        if (pending == null || result == null) {
            return;
        }
        if (pending.getAckResult() == null) {
            pending.setAckResult(result);
            pending.getLatch().countDown();
            log.info("[BeancommRcuOpenAckService][completePending][匹配到RCU A4真实执行B1记录][waitKey={}, storeId={}, roomId={}, roomNo={}, doorMac={}, a4MessageId={}, b1MessageId={}, commandName={}, resultCode={}, resultName={}, raw={}]",
                    pending.getWaitKey(), pending.getStoreId(), pending.getRoomId(), pending.getRoomNo(), pending.getDoorLockMac(),
                    pending.getMessageId(), result.getB1MessageId(), pending.getCommandName(), result.getExecuteResultCode(),
                    result.getExecuteResultName(), shortText(result.getRawHex(), 64));
        }
    }

    private AckResult buildAckResult(PendingA4 pending, LogSaveReqVO reqVO) {
        AckResult result = new AckResult();
        result.setWaitKey(pending.getWaitKey());
        result.setStoreId(reqVO.getStoreId());
        result.setRoomId(reqVO.getDeviceId());
        result.setRoomNo(reqVO.getRoom());
        result.setDeviceMac(firstNotBlank(pending.getDoorLockMac(), normalizeMac(reqVO.getDeviceMac())));
        result.setPassthroughMac(pending.getPassthroughMac());
        result.setMatchedA4MessageId(extractA4MessageIdFromB1(reqVO));
        result.setA4MessageId(pending.getMessageId());
        result.setB1MessageId(normalizeMessageId(reqVO.getMessageId()));
        result.setCommandName(pending.getCommandName());
        result.setFunctionMode(pending.getFunctionMode());
        result.setPlatformSource(pending.getPlatformSource());
        result.setUploadUser(pending.getUploadUser());
        result.setOriginalPlatformSource(StrUtil.trimToNull(reqVO.getPlatformSource()));
        result.setOriginalLogScene(StrUtil.trimToNull(reqVO.getLogScene()));
        result.setPhysicalCode(firstNotBlank(extractPhysicalCode(reqVO), normalizeHexByte(reqVO.getFunctionMode())));
        result.setOperationCode(extractOperationCode(reqVO));
        result.setExecuteResultCode(firstNotBlank(extractResultCode(reqVO), normalizeHexByte(reqVO.getExecuteResult())));
        result.setExecuteResultName(StrUtil.blankToDefault(reqVO.getExecuteResult(), resultName(result.getExecuteResultCode())));
        result.setRawHex(extractRawHex(reqVO));
        result.setEventTime(firstNotNull(reqVO.getLockEventTime(), reqVO.getSendTime()));
        return result;
    }

    private List<String> buildPossibleExactKeys(LogSaveReqVO reqVO, String a4MessageId) {
        List<String> keys = new ArrayList<>();
        String mac = normalizeMac(reqVO.getDeviceMac());
        String room = StrUtil.trimToEmpty(reqVO.getRoom());
        if (reqVO.getStoreId() != null && StrUtil.isNotBlank(room)) {
            keys.add(exactKey(reqVO.getStoreId(), room, mac, a4MessageId));
            keys.add(exactKey(reqVO.getStoreId(), room, null, a4MessageId));
        }
        if (reqVO.getStoreId() != null && reqVO.getDeviceId() != null) {
            keys.add(exactKey(reqVO.getStoreId(), String.valueOf(reqVO.getDeviceId()), mac, a4MessageId));
            keys.add(exactKey(reqVO.getStoreId(), String.valueOf(reqVO.getDeviceId()), null, a4MessageId));
        }
        return keys;
    }

    private List<String> buildPossibleRoomKeys(LogSaveReqVO reqVO) {
        List<String> keys = new ArrayList<>();
        String mac = normalizeMac(reqVO.getDeviceMac());
        String room = StrUtil.trimToEmpty(reqVO.getRoom());
        if (reqVO.getStoreId() != null && StrUtil.isNotBlank(room)) {
            keys.add(roomKey(reqVO.getStoreId(), room, mac));
            keys.add(roomKey(reqVO.getStoreId(), room, null));
        }
        if (reqVO.getStoreId() != null && reqVO.getDeviceId() != null) {
            keys.add(roomKey(reqVO.getStoreId(), String.valueOf(reqVO.getDeviceId()), mac));
            keys.add(roomKey(reqVO.getStoreId(), String.valueOf(reqVO.getDeviceId()), null));
        }
        return keys;
    }

    private void putExactKeys(PendingA4 pending) {
        if (pending == null) return;
        Collection<String> rooms = roomAliases(pending);
        for (String room : rooms) {
            exactMessageMap.put(exactKey(pending.getStoreId(), room, pending.getDoorLockMac(), pending.getMessageId()), pending);
            exactMessageMap.put(exactKey(pending.getStoreId(), room, pending.getPassthroughMac(), pending.getMessageId()), pending);
            exactMessageMap.put(exactKey(pending.getStoreId(), room, null, pending.getMessageId()), pending);
        }
    }

    private void putRoomKeys(PendingA4 pending) {
        if (pending == null) return;
        Collection<String> rooms = roomAliases(pending);
        for (String room : rooms) {
            latestRoomMap.put(roomKey(pending.getStoreId(), room, pending.getDoorLockMac()), pending);
            latestRoomMap.put(roomKey(pending.getStoreId(), room, pending.getPassthroughMac()), pending);
            latestRoomMap.put(roomKey(pending.getStoreId(), room, null), pending);
        }
    }

    private Collection<String> roomAliases(PendingA4 pending) {
        List<String> rooms = new ArrayList<>();
        if (pending == null) return rooms;
        if (StrUtil.isNotBlank(pending.getRoomNo())) rooms.add(pending.getRoomNo());
        if (pending.getRoomId() != null) rooms.add(String.valueOf(pending.getRoomId()));
        return rooms;
    }

    private String buildWaitKey(Long storeId, Long roomId, String doorMac, String messageId) {
        return String.valueOf(storeId) + "|" + String.valueOf(roomId) + "|" + StrUtil.blankToDefault(doorMac, "-") + "|" + normalizeMessageId(messageId);
    }

    private String exactKey(Long storeId, String room, String mac, String messageId) {
        return String.valueOf(storeId) + "|" + StrUtil.trimToEmpty(room) + "|" + StrUtil.blankToDefault(normalizeMac(mac), "-") + "|" + normalizeMessageId(messageId);
    }

    private String roomKey(Long storeId, String room, String mac) {
        return String.valueOf(storeId) + "|" + StrUtil.trimToEmpty(room) + "|" + StrUtil.blankToDefault(normalizeMac(mac), "-");
    }

    private String extractA4MessageIdFromB1(LogSaveReqVO reqVO) {
        String content = firstNotBlank(reqVO == null ? null : reqVO.getContent(), extractContentFromDescription(reqVO == null ? null : reqVO.getDescription()), extractContentFromRaw(extractRawHex(reqVO)));
        String normalized = normalizeHexValue(content);
        if (StrUtil.isBlank(normalized)) {
            return null;
        }
        if (isAll(normalized, 'F') || isAll(normalized, '0')) {
            return null;
        }
        if (normalized.length() >= 6) {
            return normalized.substring(normalized.length() - 6);
        }
        return null;
    }

    private String extractContentFromDescription(String description) {
        if (StrUtil.isBlank(description)) return null;
        Matcher matcher = CONTENT_PATTERN.matcher(description);
        return matcher.find() ? matcher.group(1) : null;
    }

    private String extractRawHex(LogSaveReqVO reqVO) {
        if (reqVO == null) return null;
        String raw = normalizeHexValue(reqVO.getContentStr());
        if (isPhysicalRecordHex(raw)) return raw;
        String desc = reqVO.getDescription();
        if (StrUtil.isNotBlank(desc)) {
            Matcher matcher = RAW_DATA_PATTERN.matcher(desc);
            if (matcher.find()) {
                return normalizeHexValue(matcher.group(1));
            }
        }
        return raw;
    }

    private String extractContentFromRaw(String rawHex) {
        String raw = normalizeHexValue(rawHex);
        if (!isPhysicalRecordHex(raw)) return null;
        if (raw.length() >= 40) {
            return safeSubstring(raw, 30, 38);
        }
        if (raw.length() >= 24) {
            return safeSubstring(raw, 14, Math.max(14, raw.length() - 2));
        }
        return null;
    }

    private String extractPhysicalCode(LogSaveReqVO reqVO) {
        String raw = extractRawHex(reqVO);
        if (isPhysicalRecordHex(raw)) {
            if (raw.length() >= 40) return safeSubstring(raw, 16, 18);
            if (raw.length() >= 24) return safeSubstring(raw, 10, 12);
        }
        return null;
    }

    private String extractOperationCode(LogSaveReqVO reqVO) {
        String raw = extractRawHex(reqVO);
        if (isPhysicalRecordHex(raw)) {
            if (raw.length() >= 40) return safeSubstring(raw, 28, 30);
            if (raw.length() >= 24) return safeSubstring(raw, 12, 14);
        }
        if (reqVO != null && StrUtil.isNotBlank(reqVO.getDescription())) {
            Matcher matcher = Pattern.compile("操作模式[^()（）]{0,40}[（(]([0-9A-Fa-f]{2})[)）]").matcher(reqVO.getDescription());
            if (matcher.find()) return normalizeHexByte(matcher.group(1));
        }
        return null;
    }

    private String extractResultCode(LogSaveReqVO reqVO) {
        String raw = extractRawHex(reqVO);
        if (isPhysicalRecordHex(raw) && raw.length() >= 2) {
            return raw.substring(raw.length() - 2);
        }
        if (reqVO != null && StrUtil.isNotBlank(reqVO.getDescription())) {
            Matcher matcher = Pattern.compile("执行结果[^()（）]{0,40}[（(]([0-9A-Fa-f]{2})[)）]").matcher(reqVO.getDescription());
            if (matcher.find()) return normalizeHexByte(matcher.group(1));
        }
        return null;
    }

    private boolean isPhysicalRecord(String cmd) {
        return StrUtil.equalsIgnoreCase(cmd, "B1") || StrUtil.equalsIgnoreCase(cmd, "B5");
    }

    private boolean isPhysicalRecordHex(String raw) {
        return StrUtil.isNotBlank(raw) && raw.length() >= 20
                && (StrUtil.startWithIgnoreCase(raw, "B1") || StrUtil.startWithIgnoreCase(raw, "B5"));
    }

    private String resolveRcuPlatformSource(String platformSource) {
        String value = StrUtil.trimToNull(platformSource);
        if (StrUtil.equalsIgnoreCase(value, LockLogPlatformConstants.PLATFORM_C_CLIENT_RCU)) {
            return LockLogPlatformConstants.PLATFORM_C_CLIENT_RCU;
        }
        if (StrUtil.equalsIgnoreCase(value, LockLogPlatformConstants.PLATFORM_ADMIN_RCU)) {
            return LockLogPlatformConstants.PLATFORM_ADMIN_RCU;
        }
        return LockLogPlatformConstants.PLATFORM_ADMIN_RCU;
    }

    private String resolveRcuUploadSourceText(String platformSource) {
        if (StrUtil.equalsIgnoreCase(platformSource, LockLogPlatformConstants.PLATFORM_C_CLIENT_RCU)) {
            return "C端RCU上报";
        }
        if (StrUtil.equalsIgnoreCase(platformSource, LockLogPlatformConstants.PLATFORM_ADMIN_RCU)) {
            return "后台RCU上报";
        }
        return "RCU上报";
    }

    private void cleanExpired() {
        long now = System.currentTimeMillis();
        removeExpired(waitKeyMap, now);
        removeExpired(exactMessageMap, now);
        removeExpired(latestRoomMap, now);
    }

    private void removeExpired(Map<String, PendingA4> map, long now) {
        Iterator<Map.Entry<String, PendingA4>> iterator = map.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, PendingA4> entry = iterator.next();
            PendingA4 pending = entry.getValue();
            if (pending == null || isExpired(pending, now)) {
                iterator.remove();
            }
        }
    }

    private boolean isExpired(PendingA4 pending) {
        return isExpired(pending, System.currentTimeMillis());
    }

    private boolean isExpired(PendingA4 pending, long now) {
        return pending == null || pending.getExpireMillis() < now;
    }

    private String resultName(String code) {
        if (StrUtil.equalsIgnoreCase(code, "01")) return "执行成功";
        if (StrUtil.equalsIgnoreCase(code, "00")) return "未激活状态";
        if (StrUtil.equalsIgnoreCase(code, "E1")) return "指令格式失败";
        if (StrUtil.equalsIgnoreCase(code, "E2")) return "校验位失败";
        if (StrUtil.equalsIgnoreCase(code, "E3")) return "校验密码失败";
        return StrUtil.isBlank(code) ? null : "执行结果(" + code + ")";
    }

    private String normalizeMessageId(String messageId) {
        String value = normalizeHexValue(messageId);
        if (StrUtil.isBlank(value)) return null;
        if (value.length() > 6) return value.substring(value.length() - 6);
        return StrUtil.padPre(value, 6, '0');
    }

    private String normalizeHexByte(String value) {
        String hex = normalizeHexValue(value);
        if (StrUtil.isBlank(hex)) return null;
        if (hex.length() > 2) return hex.substring(hex.length() - 2);
        return StrUtil.padPre(hex, 2, '0');
    }

    private String normalizeHexValue(String value) {
        if (value == null) return null;
        String hex = value.replace("0x", "")
                .replace("0X", "")
                .replaceAll("[^0-9A-Fa-f]", "")
                .toUpperCase(Locale.ROOT);
        return StrUtil.trimToNull(hex);
    }

    private String cleanHex(String value) {
        return StrUtil.blankToDefault(normalizeHexValue(value), "");
    }

    private String normalizeMac(String mac) {
        return normalizeHexValue(mac);
    }

    private boolean isAll(String value, char ch) {
        if (StrUtil.isBlank(value)) return false;
        for (int i = 0; i < value.length(); i++) {
            if (Character.toUpperCase(value.charAt(i)) != Character.toUpperCase(ch)) return false;
        }
        return true;
    }

    private String safeSubstring(String value, int begin, int end) {
        if (value == null || begin < 0 || end < begin || begin >= value.length()) return null;
        return value.substring(begin, Math.min(end, value.length()));
    }

    private String firstNotBlank(String... values) {
        if (values == null) return null;
        for (String value : values) {
            if (StrUtil.isNotBlank(value)) return value;
        }
        return null;
    }

    private LocalDateTime firstNotNull(LocalDateTime... values) {
        if (values == null) return null;
        for (LocalDateTime value : values) {
            if (value != null) return value;
        }
        return null;
    }

    private String shortText(String value, int max) {
        if (value == null || value.length() <= max) return value;
        return value.substring(0, max) + "...";
    }

    private String maskUser(String value) {
        if (StrUtil.isBlank(value)) return value;
        String text = value.trim();
        if (text.length() >= 11 && text.matches(".*\\d{11}.*")) {
            return text.substring(0, 3) + "****" + text.substring(text.length() - 4);
        }
        return text;
    }

    @Data
    private static class PendingA4 {
        private String waitKey;
        private Long storeId;
        private Long roomId;
        private String roomNo;
        private String doorLockMac;
        private String passthroughMac;
        private String messageId;
        private String commandName;
        private String functionMode;
        private String commandHex;
        private String platformSource;
        private String uploadUser;
        private String traceId;
        private long createMillis;
        private long expireMillis;
        private final CountDownLatch latch = new CountDownLatch(1);
        private volatile AckResult ackResult;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AckResult {
        private String waitKey;
        private Long storeId;
        private Long roomId;
        private String roomNo;
        private String deviceMac;
        private String passthroughMac;
        private String a4MessageId;
        private String matchedA4MessageId;
        private String b1MessageId;
        private String commandName;
        private String functionMode;
        private String platformSource;
        private String uploadUser;
        private String originalPlatformSource;
        private String originalLogScene;
        private String physicalCode;
        private String operationCode;
        private String executeResultCode;
        private String executeResultName;
        private String rawHex;
        private LocalDateTime eventTime;

        public boolean isSuccess() {
            return StrUtil.equalsIgnoreCase(executeResultCode, "01");
        }
    }
}
