package com.nexloko.lkl.module.hotel.service.beancomm;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.module.hotel.config.BeancommOpenProperties;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LogSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.enums.log.LockLogPlatformConstants;
import com.nexloko.lkl.module.hotel.service.log.LogService;
import com.nexloko.lkl.module.hotel.service.beancomm.dto.BeancommCallbackResponseDTO;
import com.nexloko.lkl.module.hotel.service.beancomm.dto.BeancommDeviceNotifyDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

/**
 * RCU网关设备状态 / 透传回包通知处理。
 *
 * <p>当前阶段打印 log.info，并将 RCU 网关透传回包解析后写入门锁日志。</p>
 */
@Slf4j
@Service
public class BeancommNotifyServiceImpl implements BeancommNotifyService {

    private static final String HEADER_TIMESTAMP = "X-Beancomm-Timestamp";
    private static final String HEADER_APP_ID = "X-Beancomm-AppId";
    private static final String HEADER_SIGNATURE = "X-Beancomm-Signature";

    private static final String CHANGE_PASSTHROUGH = "passthrough";
    private static final String CHANGE_PLUG_CARD = "plug_card";
    private static final String CHANGE_ON_OFF = "on_off";
    /** 详情描述统一展示北京时间。 */
    private static final DateTimeFormatter BEIJING_DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Resource
    private BeancommOpenProperties beancommOpenProperties;

    @Resource
    private LogService logService;

    @Resource
    private StoreMapper storeMapper;

    @Resource
    private RoomMapper roomMapper;

    @Override
    public BeancommCallbackResponseDTO handleDeviceNotify(BeancommDeviceNotifyDTO notifyDTO,
                                                          String rawBody,
                                                          HttpServletRequest request) {
        String timestamp = request.getHeader(HEADER_TIMESTAMP);
        String appId = request.getHeader(HEADER_APP_ID);
        String signature = request.getHeader(HEADER_SIGNATURE);

        try {
            log.info("[BeancommCallback][deviceNotify][收到RCU网关通知][timestamp={}, appId={}, signaturePresent={}, rawBody={}, notifyDTO={}]",
                    timestamp, appId, StrUtil.isNotBlank(signature), rawBody, JsonUtils.toJsonString(notifyDTO));

            verifySignatureIfNecessary(rawBody, timestamp, appId, signature);

            if (notifyDTO == null) {
                log.warn("[BeancommCallback][deviceNotify][通知实体为空][rawBody={}]", rawBody);
                return BeancommCallbackResponseDTO.fail("通知内容为空");
            }

            log.info("[BeancommCallback][deviceNotify][基础字段][hotelId={}, roomUuid={}, roomNo={}, deviceName={}, nickName={}, type={}, mac={}, subIndex={}, change={}]",
                    notifyDTO.getHotelId(),
                    notifyDTO.getRoomUuid(),
                    notifyDTO.getRoomNo(),
                    notifyDTO.getDeviceName(),
                    notifyDTO.getNickName(),
                    notifyDTO.getType(),
                    notifyDTO.getMac(),
                    notifyDTO.getSubIndex(),
                    JsonUtils.toJsonString(notifyDTO.getChange()));

            Map<String, Object> change = notifyDTO.getChange();
            if (change == null || change.isEmpty()) {
                log.warn("[BeancommCallback][deviceNotify][change为空][hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}, rawBody={}]",
                        notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getRoomNo(), notifyDTO.getType(), notifyDTO.getMac(), rawBody);
                return BeancommCallbackResponseDTO.success();
            }

            Object passthroughValue = getChangeValue(change, CHANGE_PASSTHROUGH);
            if (passthroughValue != null && StrUtil.isNotBlank(String.valueOf(passthroughValue))) {
                handlePassthrough(notifyDTO, String.valueOf(passthroughValue), rawBody);
                return BeancommCallbackResponseDTO.success();
            }

            if (hasChangeKey(change, CHANGE_PLUG_CARD)
                    || hasChangeKey(change, CHANGE_ON_OFF)
                    || "plug_card".equalsIgnoreCase(notifyDTO.getType())) {
                handlePlugCardStatus(notifyDTO, rawBody);
                return BeancommCallbackResponseDTO.success();
            }

            handleNormalStatus(notifyDTO, rawBody);
            return BeancommCallbackResponseDTO.success();
        } catch (Exception ex) {
            log.error("[BeancommCallback][deviceNotify][处理RCU网关通知失败][timestamp={}, appId={}, signaturePresent={}, rawBody={}, error={}]",
                    timestamp, appId, StrUtil.isNotBlank(signature), rawBody, ex.getMessage(), ex);
            return BeancommCallbackResponseDTO.fail(ex.getMessage());
        }
    }

    /**
     * 验签。
     *
     * <p>RCU网关文档规则：Signature = MD5(raw + Timestamp + AppSecret)。</p>
     * <p>注意：raw 必须是原始请求体字符串，不能用 DTO 重新序列化后的 JSON。</p>
     */
    private void verifySignatureIfNecessary(String rawBody,
                                            String timestamp,
                                            String appId,
                                            String signature) {
        if (!Boolean.TRUE.equals(beancommOpenProperties.getCallbackVerifySignature())) {
            log.info("[BeancommCallback][verifySignature][已跳过验签][callbackVerifySignature=false]");
            return;
        }

        if (StrUtil.isBlank(rawBody)) {
            throw new IllegalArgumentException("RCU网关通知 rawBody 为空，无法验签");
        }
        if (StrUtil.isBlank(timestamp) || StrUtil.isBlank(appId) || StrUtil.isBlank(signature)) {
            log.warn("[BeancommCallback][verifySignature][签名头缺失][timestamp={}, appId={}, signaturePresent={}]",
                    timestamp, appId, StrUtil.isNotBlank(signature));
            throw new IllegalArgumentException("RCU网关通知签名头缺失");
        }
        if (!StrUtil.equals(appId, beancommOpenProperties.getAppId())) {
            log.warn("[BeancommCallback][verifySignature][AppId不匹配][requestAppId={}, configAppId={}]",
                    appId, beancommOpenProperties.getAppId());
            throw new IllegalArgumentException("RCU网关通知 AppId 不匹配");
        }

        long nowSecond = System.currentTimeMillis() / 1000L;
        long requestSecond;
        try {
            requestSecond = Long.parseLong(timestamp);
        } catch (Exception e) {
            throw new IllegalArgumentException("RCU网关通知 timestamp 格式错误");
        }

        int toleranceSeconds = beancommOpenProperties.getCallbackTimestampToleranceSeconds() == null
                ? 600
                : beancommOpenProperties.getCallbackTimestampToleranceSeconds();
        long diffSeconds = Math.abs(nowSecond - requestSecond);
        if (diffSeconds > toleranceSeconds) {
            log.warn("[BeancommCallback][verifySignature][timestamp超时][nowSecond={}, requestSecond={}, diffSeconds={}, toleranceSeconds={}]",
                    nowSecond, requestSecond, diffSeconds, toleranceSeconds);
            throw new IllegalArgumentException("RCU网关通知 timestamp 超过允许范围");
        }

        String expected = DigestUtil.md5Hex(rawBody + timestamp + beancommOpenProperties.getSecret());
        if (!StrUtil.equalsIgnoreCase(expected, signature)) {
            log.warn("[BeancommCallback][verifySignature][签名错误][expected={}, actual={}, timestamp={}, appId={}]",
                    expected, signature, timestamp, appId);
            throw new IllegalArgumentException("RCU网关通知签名错误");
        }

        log.info("[BeancommCallback][verifySignature][验签通过][timestamp={}, appId={}, diffSeconds={}]",
                timestamp, appId, diffSeconds);
    }

    /**
     * 处理透传通知。
     */
    private void handlePassthrough(BeancommDeviceNotifyDTO notifyDTO,
                                   String passthrough,
                                   String rawBody) {
        String hex = cleanHex(passthrough);
        Integer bytes = StrUtil.isBlank(hex) ? null : hex.length() / 2;

        log.info("[BeancommCallback][passthrough][收到透传通知][hotelId={}, roomUuid={}, roomNo={}, deviceName={}, type={}, mac={}, passthrough={}, cleanHex={}, bytes={}]",
                notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getRoomNo(), notifyDTO.getDeviceName(),
                notifyDTO.getType(), notifyDTO.getMac(), passthrough, hex, bytes);

        if (StrUtil.isBlank(hex)) {
            log.warn("[BeancommCallback][passthrough][空透传内容][hotelId={}, roomUuid={}, type={}, mac={}, rawBody={}]",
                    notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getType(), notifyDTO.getMac(), rawBody);
            return;
        }

        if ((hex.length() & 1) == 1) {
            log.warn("[BeancommCallback][passthrough][HEX长度不是偶数][hotelId={}, roomUuid={}, type={}, mac={}, rawHex={}, hexLength={}]",
                    notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getType(), notifyDTO.getMac(), hex, hex.length());
            return;
        }

        if (hex.startsWith("B4")) {
            parseB4AndLog(notifyDTO, hex);
            return;
        }

        if (hex.startsWith("B5")) {
            parseB5AndLog(notifyDTO, hex);
            return;
        }

        if (hex.startsWith("A4")) {
            log.warn("[BeancommCallback][A4][收到A4透传内容][注意：这更像下发回显，不是B4执行结果][hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}, rawHex={}, bytes={}]",
                    notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getRoomNo(), notifyDTO.getType(), notifyDTO.getMac(), hex, hex.length() / 2);
            saveBeancommPassthroughLog(notifyDTO, "A4", "A4", null, null, null, null, null, hex,
                    "RCU网关透传下发回显：指令头=A4，原始数据=" + hex);
            return;
        }

        log.info("[BeancommCallback][passthrough][未知透传内容][hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}, rawHex={}, bytes={}]",
                notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getRoomNo(), notifyDTO.getType(), notifyDTO.getMac(), hex, hex.length() / 2);
    }

    /**
     * B4：门锁执行指令结果上传，11B。
     *
     * <p>B4 + messageId(3B) + result(1B) + battery(1B) + firmware(1B) + utc(4B)</p>
     */
    private void parseB4AndLog(BeancommDeviceNotifyDTO notifyDTO, String hex) {
        if (hex.length() != 22) {
            log.warn("[BeancommCallback][B4][长度异常][hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}, rawHex={}, hexLength={}, bytes={}]",
                    notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getRoomNo(), notifyDTO.getType(), notifyDTO.getMac(),
                    hex, hex.length(), hex.length() / 2);
            saveBeancommPassthroughLog(notifyDTO, "B4", "A4", null, null, null, null, null, hex,
                    "RCU网关B4门锁执行结果上传长度异常：原始数据=" + hex);
            return;
        }

        String cmd = hex.substring(0, 2);
        String messageId = hex.substring(2, 8);
        String resultCode = hex.substring(8, 10);
        String batteryHex = hex.substring(10, 12);
        String firmwareVersion = hex.substring(12, 14);
        String eventUtcHex = hex.substring(14, 22);

        Integer battery = Integer.parseInt(batteryHex, 16);
        String resultName = resolveB4ResultName(resultCode);
        String description = "RCU网关门锁执行指令结果上传：指令头=B4，指令序号=" + messageId
                + "，执行结果=" + resultName + "(" + resultCode + ")"
                + "，电量=" + battery + "%"
                + "，固件版本=" + firmwareVersion
                + "，事件时间=" + eventUtcText(eventUtcHex)
                + "，原始数据=" + hex;

        log.info("[BeancommCallback][B4][门锁执行指令结果上传][hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}, cmd={}, messageId={}, resultCode={}, resultName={}, battery={}, firmwareVersion={}, eventUtcHex={}, rawHex={}]",
                notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getRoomNo(), notifyDTO.getType(), notifyDTO.getMac(),
                cmd, messageId, resultCode, resultName, battery, firmwareVersion, eventUtcHex, hex);

        saveBeancommPassthroughLog(notifyDTO, cmd, "A4", messageId, resultName, battery + "%", firmwareVersion,
                utcHexToBeijingLocalDateTime(eventUtcHex), hex, description);
    }

    /**
     * B5：门锁物理操作记录上传。
     *
     * <p>RCU网关现网可能出现两种长度：</p>
     * <ul>
     *     <li>完整 B1 兼容格式：B5 + utc(4B) + 当前序号(3B) + 物理动作(1B) + 楼栋(1B) + 楼层(1B) + 店标识后3B + 操作模式(1B) + 内容(4B) + 结果(1B)</li>
     *     <li>紧凑格式：B5 + utc(4B) + 物理动作(1B) + 操作模式(1B) + 内容(NB) + 结果(1B)</li>
     * </ul>
     */
    private void parseB5AndLog(BeancommDeviceNotifyDTO notifyDTO, String hex) {
        String utcHex = safeSubstring(hex, 2, 10);
        String messageId = null;
        String physicalActionCode = null;
        String building = null;
        String floor = null;
        String operationModeCode = null;
        String content = null;
        String resultCode = safeSubstring(hex, hex.length() - 2, hex.length());

        if (hex.length() >= 40) {
            messageId = safeSubstring(hex, 10, 16);
            physicalActionCode = safeSubstring(hex, 16, 18);
            building = safeSubstring(hex, 18, 20);
            floor = safeSubstring(hex, 20, 22);
            operationModeCode = safeSubstring(hex, 28, 30);
            content = safeSubstring(hex, 30, 38);
        } else if (hex.length() >= 24) {
            physicalActionCode = safeSubstring(hex, 10, 12);
            operationModeCode = safeSubstring(hex, 12, 14);
            content = safeSubstring(hex, 14, hex.length() - 2);
            // 现网紧凑格式里 content 常携带 A4 指令序号或动作内容，保留到 content 字段。
            if (content != null && content.length() >= 6) {
                messageId = content.substring(content.length() - 6);
            }
        }

        String physicalActionName = resolveB1PhysicalActionName(physicalActionCode);
        String operationModeName = resolveB1OperationModeName(operationModeCode);
        String resultName = resolveB4ResultName(resultCode);
        String description = "RCU网关门锁物理动作记录上传：事件时间=" + eventUtcText(utcHex)
                + "，当前存储日志的序号=" + StrUtil.blankToDefault(messageId, "-")
                + "，物理动作模式=" + physicalActionName + "(" + StrUtil.blankToDefault(physicalActionCode, "-") + ")"
                + "，操作模式=" + operationModeName + "(" + StrUtil.blankToDefault(operationModeCode, "-") + ")"
                + "，楼栋=" + StrUtil.blankToDefault(building, "-")
                + "，楼层=" + StrUtil.blankToDefault(floor, "-")
                + "，内容=" + StrUtil.blankToDefault(content, "-")
                + "，执行结果=" + resultName + "(" + StrUtil.blankToDefault(resultCode, "-") + ")"
                + "，原始数据=" + hex;

        log.info("[BeancommCallback][B5][门锁物理操作记录上传][hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}, physicalActionCode={}, physicalActionName={}, operationModeCode={}, operationModeName={}, resultCode={}, resultName={}, rawHex={}]",
                notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getRoomNo(), notifyDTO.getType(), notifyDTO.getMac(),
                physicalActionCode, physicalActionName, operationModeCode, operationModeName, resultCode, resultName, hex);

        saveBeancommPassthroughLog(notifyDTO, "B5", "B5", messageId, resultName, null, null,
                utcHexToBeijingLocalDateTime(utcHex), hex, description, physicalActionCode, building, floor, content, operationModeName);
    }

    /**
     * 插卡取电状态通知。
     */
    private void handlePlugCardStatus(BeancommDeviceNotifyDTO notifyDTO,
                                      String rawBody) {
        Object plugCard = getChangeValue(notifyDTO.getChange(), CHANGE_PLUG_CARD);
        Object onOff = getChangeValue(notifyDTO.getChange(), CHANGE_ON_OFF);

        log.info("[BeancommCallback][plugCardStatus][收到插卡取电状态通知][hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}, plugCard={}, onOff={}, change={}, rawBody={}]",
                notifyDTO.getHotelId(),
                notifyDTO.getRoomUuid(),
                notifyDTO.getRoomNo(),
                notifyDTO.getType(),
                notifyDTO.getMac(),
                JsonUtils.toJsonString(plugCard),
                JsonUtils.toJsonString(onOff),
                JsonUtils.toJsonString(notifyDTO.getChange()),
                rawBody);
    }

    /**
     * 普通状态通知。
     */
    private void handleNormalStatus(BeancommDeviceNotifyDTO notifyDTO,
                                    String rawBody) {
        log.info("[BeancommCallback][status][收到普通状态通知][hotelId={}, roomUuid={}, roomNo={}, deviceName={}, type={}, mac={}, change={}, rawBody={}]",
                notifyDTO.getHotelId(),
                notifyDTO.getRoomUuid(),
                notifyDTO.getRoomNo(),
                notifyDTO.getDeviceName(),
                notifyDTO.getType(),
                notifyDTO.getMac(),
                JsonUtils.toJsonString(notifyDTO.getChange()),
                rawBody);
    }

    private Object getChangeValue(Map<String, Object> change, String key) {
        if (change == null || key == null) {
            return null;
        }
        Object value = change.get(key);
        if (value != null) {
            return value;
        }
        for (Map.Entry<String, Object> entry : change.entrySet()) {
            if (key.equalsIgnoreCase(entry.getKey())) {
                return entry.getValue();
            }
        }
        return null;
    }

    private boolean hasChangeKey(Map<String, Object> change, String key) {
        if (change == null || key == null) {
            return false;
        }
        if (change.containsKey(key)) {
            return true;
        }
        for (String itemKey : change.keySet()) {
            if (key.equalsIgnoreCase(itemKey)) {
                return true;
            }
        }
        return false;
    }

    private String cleanHex(String hex) {
        if (hex == null) {
            return null;
        }
        return hex.trim()
                .replace(" ", "")
                .replace(":", "")
                .replace("-", "")
                .replace("0x", "")
                .replace("0X", "")
                .toUpperCase(Locale.ROOT);
    }

    private void saveBeancommPassthroughLog(BeancommDeviceNotifyDTO notifyDTO,
                                           String cmd,
                                           String sendCmd,
                                           String messageId,
                                           String executeResult,
                                           String power,
                                           String version,
                                           LocalDateTime sendTime,
                                           String rawHex,
                                           String description) {
        saveBeancommPassthroughLog(notifyDTO, cmd, sendCmd, messageId, executeResult, power, version,
                sendTime, rawHex, description, null, null, null, null, null);
    }

    private void saveBeancommPassthroughLog(BeancommDeviceNotifyDTO notifyDTO,
                                           String cmd,
                                           String sendCmd,
                                           String messageId,
                                           String executeResult,
                                           String power,
                                           String version,
                                           LocalDateTime sendTime,
                                           String rawHex,
                                           String description,
                                           String functionMode,
                                           String building,
                                           String floor,
                                           String content,
                                           String sourceName) {
        try {
            BeancommRoomContext context = resolveRoomContext(notifyDTO);
            LogSaveReqVO logVO = new LogSaveReqVO();
            logVO.setStoreId(context.storeId);
            logVO.setDeviceId(context.roomId);
            logVO.setRoom(context.roomNo);
            logVO.setType(2);
            logVO.setLogScene("BEANCOMM_CALLBACK");
            logVO.setPlatformSource(LockLogPlatformConstants.PLATFORM_BEANCOMM);
            logVO.setCmd(cmd);
            logVO.setSendCmd(sendCmd);
            logVO.setMessageId(messageId);
            logVO.setSource(StrUtil.blankToDefault(sourceName, "RCU网关上报"));
            logVO.setExecuteResult(executeResult);
            logVO.setPower(power);
            logVO.setVersion(version);
            // B4/B5 回包里的 UTC 是门锁真实发生时间，统一转成北京时间后同时写入新旧字段，
            // 避免 sendTime 保存 UTC、lock_event_time 保存北京时间导致页面互相兜底时又差 8 小时。
            logVO.setSendTime(sendTime);
            logVO.setLockEventTime(sendTime);
            logVO.setDeviceMac(cleanHex(notifyDTO == null ? null : notifyDTO.getMac()));
            logVO.setFunctionMode(functionMode);
            logVO.setBuilding(building);
            logVO.setFloor(floor);
            logVO.setContent(StrUtil.blankToDefault(content, rawHex));
            logVO.setContentStr(description);
            logVO.setDescription(description);
            logService.createLog(logVO);
        } catch (Exception ex) {
            log.error("[BeancommCallback][saveBeancommPassthroughLog][写入Mongo门锁日志失败][hotelId={}, roomUuid={}, roomNo={}, mac={}, cmd={}, rawHex={}, error={}]",
                    notifyDTO == null ? null : notifyDTO.getHotelId(),
                    notifyDTO == null ? null : notifyDTO.getRoomUuid(),
                    notifyDTO == null ? null : notifyDTO.getRoomNo(),
                    notifyDTO == null ? null : notifyDTO.getMac(),
                    cmd, rawHex, ex.getMessage(), ex);
        }
    }

    private BeancommRoomContext resolveRoomContext(BeancommDeviceNotifyDTO notifyDTO) {
        BeancommRoomContext context = new BeancommRoomContext();
        context.roomNo = notifyDTO == null ? null : notifyDTO.getRoomNo();
        if (notifyDTO == null) {
            return context;
        }

        StoreDO store = null;
        if (notifyDTO.getHotelId() != null) {
            store = storeMapper.selectOne(new LambdaQueryWrapper<StoreDO>()
                    .eq(StoreDO::getBeancommHotelId, notifyDTO.getHotelId())
                    .eq(StoreDO::getDeleted, false)
                    .last("LIMIT 1"));
        }
        if (store != null) {
            context.storeId = store.getId();
        }

        if (store != null) {
            LambdaQueryWrapper<RoomDO> wrapper = new LambdaQueryWrapper<RoomDO>()
                    .eq(RoomDO::getStoreId, store.getId())
                    .eq(RoomDO::getDeleted, false)
                    .last("LIMIT 1");
            wrapper.and(item -> {
                boolean hasAny = false;
                if (StrUtil.isNotBlank(notifyDTO.getRoomUuid())) {
                    item.eq(RoomDO::getBeancommRoomUuid, notifyDTO.getRoomUuid());
                    hasAny = true;
                }
                if (StrUtil.isNotBlank(notifyDTO.getRoomNo())) {
                    if (hasAny) {
                        item.or();
                    }
                    item.eq(RoomDO::getBeancommRoomNo, notifyDTO.getRoomNo())
                            .or().eq(RoomDO::getNum, notifyDTO.getRoomNo())
                            .or().eq(RoomDO::getNickNum, notifyDTO.getRoomNo());
                }
            });
            RoomDO room = roomMapper.selectOne(wrapper);
            if (room != null) {
                context.roomId = room.getId();
                context.roomNo = StrUtil.blankToDefault(room.getNum(), StrUtil.blankToDefault(room.getNickNum(), notifyDTO.getRoomNo()));
            }
        }
        return context;
    }

    /**
     * 将门锁回包里的 4B UTC 秒转成北京时间。
     *
     * <p>B4/B5 的 UTC 字段是门锁实际事件时间；保存到 MongoDB 的 lock_event_time / sendTime
     * 都使用北京时间语义，页面不再出现少 8 小时或 1970 时间。</p>
     */
    private LocalDateTime utcHexToBeijingLocalDateTime(String utcHex) {
        if (StrUtil.isBlank(utcHex)) {
            return null;
        }
        try {
            long second = Long.parseUnsignedLong(utcHex, 16);
            if (second <= 0) {
                return null;
            }
            return LocalDateTime.ofInstant(Instant.ofEpochSecond(second), ZoneOffset.ofHours(8));
        } catch (Exception ex) {
            return null;
        }
    }

    private String eventUtcText(String utcHex) {
        LocalDateTime time = utcHexToBeijingLocalDateTime(utcHex);
        return time == null ? StrUtil.blankToDefault(utcHex, "-")
                : time.format(BEIJING_DATE_TIME_FORMATTER);
    }

    private String safeSubstring(String text, int begin, int end) {
        if (text == null || begin < 0 || end < begin || text.length() < end) {
            return null;
        }
        return text.substring(begin, end);
    }

    private String resolveB1PhysicalActionName(String code) {
        if (StrUtil.isBlank(code)) {
            return "未知物理动作";
        }
        switch (code.toUpperCase(Locale.ROOT)) {
            case "01": return "外开门";
            case "02": return "内开门";
            case "03": return "钥匙开门";
            case "04": return "关门成功";
            case "05": return "反锁开启";
            case "06": return "反锁关闭";
            case "07": return "斜舌出";
            case "08": return "斜舌进去";
            case "09": return "低于40%电量报警";
            case "0A": return "低于20%电量报警";
            case "0B": return "假锁预警";
            case "0C": return "离合延时关闭电机";
            case "0D": return "离合自动关闭电机";
            case "0E": return "离合电机开启";
            case "FF": return "非物理动作";
            default: return "未知物理动作";
        }
    }

    private String resolveB1OperationModeName(String code) {
        if (StrUtil.isBlank(code)) {
            return "未知操作模式";
        }
        switch (code.toUpperCase(Locale.ROOT)) {
            case "10": return "客户卡刷卡";
            case "11": return "其他卡刷卡";
            case "12": return "楼层卡刷卡";
            case "13": return "楼栋卡刷卡";
            case "14": return "身份证刷卡";
            case "15": return "蓝牙开锁";
            case "16": return "密码按键开锁";
            case "17": return "扫码开锁";
            case "18": return "干接点开锁";
            case "19": return "测试A卡";
            case "1A": return "测试B卡开锁";
            case "1B": return "离线制卡开锁";
            case "FF": return "物理动作";
            default: return "未知操作模式";
        }
    }

    private static class BeancommRoomContext {
        private Long storeId;
        private Long roomId;
        private String roomNo;
    }

    private String resolveB4ResultName(String code) {
        if ("01".equalsIgnoreCase(code)) {
            return "执行成功";
        }
        if ("02".equalsIgnoreCase(code)) {
            return "删除一个凭证成功";
        }
        if ("03".equalsIgnoreCase(code)) {
            return "删除所有凭证成功";
        }
        if ("04".equalsIgnoreCase(code)) {
            return "操作凭证失败";
        }
        if ("05".equalsIgnoreCase(code)) {
            return "没有找到凭证";
        }
        if ("06".equalsIgnoreCase(code)) {
            return "指令操作码没有找到";
        }
        if ("E0".equalsIgnoreCase(code)) {
            return "未激活状态";
        }
        if ("E1".equalsIgnoreCase(code)) {
            return "指令格式失败";
        }
        if ("E2".equalsIgnoreCase(code)) {
            return "校验位失败";
        }
        if ("E3".equalsIgnoreCase(code)) {
            return "校验密码失败";
        }
        if ("E4".equalsIgnoreCase(code)) {
            return "已反锁-不可开锁失败";
        }
        if ("E5".equalsIgnoreCase(code)) {
            return "指令时间过期";
        }
        if ("E6".equalsIgnoreCase(code)) {
            return "普通开锁失败-基准ID过期";
        }
        if ("E7".equalsIgnoreCase(code)) {
            return "楼层开锁失败-通卡基准ID过期";
        }
        if ("E8".equalsIgnoreCase(code)) {
            return "楼栋开锁失败-通卡基准ID过期";
        }
        if ("E9".equalsIgnoreCase(code)) {
            return "楼栋标识错误";
        }
        if ("EA".equalsIgnoreCase(code)) {
            return "楼栋标识错误";
        }
        if ("EB".equalsIgnoreCase(code)) {
            return "套房外门标识错误";
        }
        if ("EC".equalsIgnoreCase(code)) {
            return "套房内门标识错误";
        }
        if ("ED".equalsIgnoreCase(code)) {
            return "凭证不存在";
        }
        if ("EE".equalsIgnoreCase(code)) {
            return "CPU卡读卡失败";
        }
        if ("EF".equalsIgnoreCase(code)) {
            return "未配置主机MAC";
        }
        if ("F0".equalsIgnoreCase(code)) {
            return "扇区密码错误";
        }
        if ("F1".equalsIgnoreCase(code)) {
            return "房号不匹配-营销制卡";
        }
        if ("F2".equalsIgnoreCase(code)) {
            return "房号对应MAC不匹配";
        }
        if ("F3".equalsIgnoreCase(code)) {
            return "营销基准ID过期";
        }
        if ("F4".equalsIgnoreCase(code)) {
            return "未到入住时间";
        }
        if ("F5".equalsIgnoreCase(code)) {
            return "多门卡开锁失败-基准ID过期";
        }
        if ("F6".equalsIgnoreCase(code)) {
            return "多门卡开锁失败-不在时间段内";
        }
        if ("F7".equalsIgnoreCase(code)) {
            return "临时卡开锁失败-基准ID过期";
        }
        return "未知结果码";
    }
}
