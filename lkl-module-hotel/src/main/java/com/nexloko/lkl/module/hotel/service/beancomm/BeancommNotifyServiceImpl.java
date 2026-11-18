package com.nexloko.lkl.module.hotel.service.beancomm;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.tenant.core.context.TenantContextHolder;
import com.nexloko.lkl.framework.tenant.core.util.TenantUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.module.hotel.config.BeancommOpenProperties;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LogSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.enums.log.LockLogPlatformConstants;
import com.nexloko.lkl.module.hotel.service.log.LogService;
import com.nexloko.lkl.module.hotel.service.log.UnifiedLockLogService;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkDeferredExecutor;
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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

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
    private static final String BEANCOMM_TYPE_PLUG_CARD = "plug_card";
    private static final String BEANCOMM_TYPE_DRY_CONTACT = "dry_contact";
    private static final String BEANCOMM_TYPE_GATEWAY = "gateway";
    private static final String BIND_ROLE_MASTER_LOCK = "MASTER_LOCK";
    private static final String BIND_ROLE_DOOR_LOCK_MODULE = "DOOR_LOCK_MODULE";
    private static final String BIND_ROLE_POWER_SWITCH = "POWER_SWITCH";
    private static final String BIND_ROLE_DRY_CONTACT = "DRY_CONTACT";
    private static final String BIND_ROLE_GATEWAY = "GATEWAY";
    private static final int DEVICE_TYPE_DOOR_LOCK = 1;
    private static final int DEVICE_TYPE_DRY_CONTACT = 2;
    private static final int DEVICE_TYPE_DOOR_LOCK_MODULE = 3;
    private static final int DEVICE_TYPE_POWER_SWITCH = 4;
    private static final int DEVICE_TYPE_GATEWAY = 7;

    /** 详情描述统一展示北京时间。 */
    private static final DateTimeFormatter BEIJING_DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Resource
    private BeancommOpenProperties beancommOpenProperties;

    @Resource
    private LogService logService;
    @Resource private UnifiedLockLogService unifiedLockLogService;
    @Resource private UplinkDeferredExecutor deferredExecutor;

    @Resource
    private StoreMapper storeMapper;

    @Resource
    private RoomMapper roomMapper;

    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;

    @Resource
    private BeancommDeviceOnlineStatusService beancommDeviceOnlineStatusService;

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

            // 先做在线状态同步：透传、插卡取电、普通状态都可作为设备最近可达/离线的依据。
            // 不影响后续 B4/B5 门锁日志、插卡取电日志等业务处理；同步失败内部吞掉并记录日志。
            beancommDeviceOnlineStatusService.handleNotify(notifyDTO, rawBody);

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
            throw exception(HOTEL_BEANCOMM_NOTIFY_190);
        }
        if (StrUtil.isBlank(timestamp) || StrUtil.isBlank(appId) || StrUtil.isBlank(signature)) {
            log.warn("[BeancommCallback][verifySignature][签名头缺失][timestamp={}, appId={}, signaturePresent={}]",
                    timestamp, appId, StrUtil.isNotBlank(signature));
            throw exception(HOTEL_BEANCOMM_NOTIFY_191);
        }
        if (!StrUtil.equals(appId, beancommOpenProperties.getAppId())) {
            log.warn("[BeancommCallback][verifySignature][AppId不匹配][requestAppId={}, configAppId={}]",
                    appId, beancommOpenProperties.getAppId());
            throw exception(HOTEL_BEANCOMM_NOTIFY_192);
        }

        long nowSecond = System.currentTimeMillis() / 1000L;
        long requestSecond;
        try {
            requestSecond = Long.parseLong(timestamp);
        } catch (Exception e) {
            throw exception(HOTEL_BEANCOMM_NOTIFY_193);
        }

        int toleranceSeconds = beancommOpenProperties.getCallbackTimestampToleranceSeconds() == null
                ? 600
                : beancommOpenProperties.getCallbackTimestampToleranceSeconds();
        long diffSeconds = Math.abs(nowSecond - requestSecond);
        if (diffSeconds > toleranceSeconds) {
            log.warn("[BeancommCallback][verifySignature][timestamp超时][nowSecond={}, requestSecond={}, diffSeconds={}, toleranceSeconds={}]",
                    nowSecond, requestSecond, diffSeconds, toleranceSeconds);
            throw exception(HOTEL_BEANCOMM_NOTIFY_194);
        }

        String expected = DigestUtil.md5Hex(rawBody + timestamp + beancommOpenProperties.getSecret());
        if (!StrUtil.equalsIgnoreCase(expected, signature)) {
            log.warn("[BeancommCallback][verifySignature][签名错误][expected={}, actual={}, timestamp={}, appId={}]",
                    expected, signature, timestamp, appId);
            throw exception(HOTEL_BEANCOMM_NOTIFY_195);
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
        if (!hex.matches("B4[0-9A-F]{20}")) {
            log.warn("[BeancommCallback][B4][长度异常][hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}, rawHex={}, hexLength={}, bytes={}]",
                    notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getRoomNo(), notifyDTO.getType(), notifyDTO.getMac(),
                    hex, hex.length(), hex.length() / 2);
            saveBeancommPassthroughLog(notifyDTO, "B4", "A4", null, null, null, null, null, hex,
                    "RCU网关B4门锁执行结果上传长度异常：原始数据=" + hex);
            return;
        }

        Instant received = Instant.now();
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

        updateRoomPowerFromB4(notifyDTO, battery, eventUtcHex, hex);

        Runnable saveLegacy = () -> saveBeancommPassthroughLog(notifyDTO, cmd, "A4", messageId,
                resultName, battery + "%", firmwareVersion, utcHexToBeijingLocalDateTime(eventUtcHex),
                hex, description);
        if (!Boolean.TRUE.equals(beancommOpenProperties.getCallbackVerifySignature())) {
            saveLegacy.run();
            return;
        }
        deferredExecutor.execute(() -> projectB4(notifyDTO, messageId, hex, received, saveLegacy, false));
    }

    private void projectB4(BeancommDeviceNotifyDTO notifyDTO, String messageId, String rawHex,
                           Instant received, Runnable saveLegacy, boolean finalAttempt) {
        try {
            BeancommRoomContext context = resolveRoomContext(notifyDTO);
            if (context.tenantId != null && context.storeId != null && context.roomId != null) {
                RoomDeviceBindDO lock = TenantUtils.executeIgnore(() ->
                        selectBestDoorLockBindForCallbackLog(context.storeId, context.roomId));
                String lockMac = cleanHex(macFromBind(lock));
                if (lockMac != null && lockMac.matches("[0-9A-F]{12}")) {
                    String eventId = "rcu-b4-" + DigestUtil.sha256Hex(rawHex);
                    String exchangePrefix = "rcu-a4-" + messageId + "-";
                    if (finalAttempt) {
                        unifiedLockLogService.recordGatewayReplyToExchange(context.tenantId, context.storeId,
                                lock.getDeviceId(), context.roomNo, lockMac, exchangePrefix, eventId, rawHex, received);
                    } else if (!unifiedLockLogService.tryRecordGatewayReplyToExchange(context.tenantId, context.storeId,
                            lock.getDeviceId(), context.roomNo, lockMac, exchangePrefix, eventId, rawHex, received)) {
                        retryB4AfterDownlink(notifyDTO, messageId, rawHex, received, saveLegacy);
                    }
                    return;
                }
            }
        } catch (RuntimeException ex) {
            if (!finalAttempt) {
                retryB4AfterDownlink(notifyDTO, messageId, rawHex, received, saveLegacy);
                return;
            }
            log.warn("[门锁日志][RCU 回包投影失败，保留兼容日志][消息号={}]", messageId, ex);
        }
        saveLegacy.run();
    }

    private void retryB4AfterDownlink(BeancommDeviceNotifyDTO notifyDTO, String messageId, String rawHex,
                                      Instant received, Runnable saveLegacy) {
        // 回包可能先于翼数 HTTP 完成。短路尝试失败时，等原 HTTP 期满后再决定是否独立入库。
        Integer configuredTimeout = beancommOpenProperties.getReadTimeoutMillis();
        long timeout = configuredTimeout == null ? 10_000 : Math.max(1000, configuredTimeout);
        long elapsed = Instant.now().toEpochMilli() - received.toEpochMilli();
        long delay = Math.max(0, timeout + 500 - elapsed);
        CompletableFuture.delayedExecutor(delay, TimeUnit.MILLISECONDS, deferredExecutor::execute)
                .execute(() -> projectB4(notifyDTO, messageId, rawHex, received, saveLegacy, true));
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

        // 插卡取电/通电状态也要落 Mongo 门锁日志，后续告警中心才能判断：
        // 1）非入住期通电提醒；2）非入住期外开后持续通电超过 1 小时的疑似飞房。
        saveBeancommPlugCardStatusLog(notifyDTO, plugCard, onOff, rawBody);
    }

    private void saveBeancommPlugCardStatusLog(BeancommDeviceNotifyDTO notifyDTO,
                                               Object plugCard,
                                               Object onOff,
                                               String rawBody) {
        try {
            BeancommRoomContext context = resolveRoomContext(notifyDTO);
            boolean powerOn = isTruthy(plugCard) || isTruthy(onOff);
            boolean powerOff = isFalsy(plugCard) || isFalsy(onOff);
            String statusText;
            if (powerOn) {
                statusText = "插卡取电/通电";
            } else if (powerOff) {
                statusText = "拔卡断电/断电";
            } else {
                statusText = "插卡取电状态未知";
            }

            LocalDateTime eventTime = LocalDateTime.now();
            LogSaveReqVO logVO = new LogSaveReqVO();
            logVO.setStoreId(context.storeId);
            logVO.setDeviceId(context.roomId);
            logVO.setRoom(context.roomNo);
            logVO.setType(2);
            logVO.setLogScene("BEANCOMM_CALLBACK");
            logVO.setPlatformSource(LockLogPlatformConstants.PLATFORM_BEANCOMM);
            logVO.setCmd("POWER");
            logVO.setSendCmd("POWER");
            logVO.setMessageId("PLUG_CARD_" + System.currentTimeMillis());
            logVO.setSource("RCU网关上报");
            logVO.setExecuteResult(statusText);
            logVO.setSendTime(eventTime);
            logVO.setLockEventTime(eventTime);
            String logDeviceMac = resolveDoorLockMacForCallbackLog(context, notifyDTO);
            logVO.setDeviceMac(StrUtil.blankToDefault(logDeviceMac, cleanHex(notifyDTO == null ? null : notifyDTO.getMac())));
            logVO.setStoreCode(context.storeCode);
            logVO.setContent(statusText);
            String description = "RCU网关插卡取电状态上报：" + statusText
                    + "，plug_card=" + JsonUtils.toJsonString(plugCard)
                    + "，on_off=" + JsonUtils.toJsonString(onOff)
                    + "，change=" + JsonUtils.toJsonString(notifyDTO == null ? null : notifyDTO.getChange());
            logVO.setContentStr(description);
            logVO.setDescription(description + "，rawBody=" + StrUtil.blankToDefault(rawBody, "-"));
            createLogWithResolvedTenant(context, logVO);
        } catch (Exception ex) {
            log.error("[BeancommCallback][saveBeancommPlugCardStatusLog][写入插卡取电Mongo日志失败][hotelId={}, roomUuid={}, roomNo={}, mac={}, plugCard={}, onOff={}, error={}]",
                    notifyDTO == null ? null : notifyDTO.getHotelId(),
                    notifyDTO == null ? null : notifyDTO.getRoomUuid(),
                    notifyDTO == null ? null : notifyDTO.getRoomNo(),
                    notifyDTO == null ? null : notifyDTO.getMac(),
                    JsonUtils.toJsonString(plugCard), JsonUtils.toJsonString(onOff), ex.getMessage(), ex);
        }
    }

    private boolean isTruthy(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean) {
            return Boolean.TRUE.equals(value);
        }
        if (value instanceof Number) {
            return ((Number) value).intValue() > 0;
        }
        String text = String.valueOf(value).trim().toLowerCase(Locale.ROOT);
        return "1".equals(text) || "true".equals(text) || "on".equals(text) || "open".equals(text)
                || "yes".equals(text) || "online".equals(text) || "power_on".equals(text)
                || text.contains("通电") || text.contains("插卡") || text.contains("有卡") || text.contains("取电");
    }

    private boolean isFalsy(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean) {
            return Boolean.FALSE.equals(value);
        }
        if (value instanceof Number) {
            return ((Number) value).intValue() == 0;
        }
        String text = String.valueOf(value).trim().toLowerCase(Locale.ROOT);
        return "0".equals(text) || "false".equals(text) || "off".equals(text) || "close".equals(text)
                || "no".equals(text) || "offline".equals(text) || "power_off".equals(text)
                || text.contains("断电") || text.contains("拔卡") || text.contains("无卡") || text.contains("关电");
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
            // 这里保持历史兼容：房间日志查询会同时按 deviceId、room、deviceMac 关联。
            // RCU 回调里 deviceId 没有真实门锁设备 ID，所以保存当前房间 ID，避免外部物理上报无法归属到房间。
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
            String logDeviceMac = resolveDoorLockMacForCallbackLog(context, notifyDTO);
            logVO.setDeviceMac(StrUtil.blankToDefault(logDeviceMac, cleanHex(notifyDTO == null ? null : notifyDTO.getMac())));
            logVO.setStoreCode(context.storeCode);
            logVO.setFunctionMode(functionMode);
            logVO.setBuilding(building);
            logVO.setFloor(floor);
            logVO.setContent(StrUtil.blankToDefault(content, rawHex));
            logVO.setContentStr(description);
            logVO.setDescription(description);
            createLogWithResolvedTenant(context, logVO);
        } catch (Exception ex) {
            log.error("[BeancommCallback][saveBeancommPassthroughLog][写入Mongo门锁日志失败][hotelId={}, roomUuid={}, roomNo={}, mac={}, cmd={}, rawHex={}, error={}]",
                    notifyDTO == null ? null : notifyDTO.getHotelId(),
                    notifyDTO == null ? null : notifyDTO.getRoomUuid(),
                    notifyDTO == null ? null : notifyDTO.getRoomNo(),
                    notifyDTO == null ? null : notifyDTO.getMac(),
                    cmd, rawHex, ex.getMessage(), ex);
        }
    }

    /**
     * B4 回包包含真实门锁电量，必须即时同步到 h_room.power。
     *
     * <p>原来只写入门锁日志 power 字段，房态卡片、远程控制弹窗等页面仍然读取 h_room.power，
     * 所以前端看不到即时电量，甚至会继续展示 255% 这类无效值。</p>
     */
    private void updateRoomPowerFromB4(BeancommDeviceNotifyDTO notifyDTO,
                                       Integer battery,
                                       String eventUtcHex,
                                       String rawHex) {
        Integer power = normalizePower(battery);
        if (power == null) {
            log.info("[BeancommCallback][B4][忽略无效电量][hotelId={}, roomUuid={}, roomNo={}, mac={}, battery={}, rawHex={}]",
                    notifyDTO == null ? null : notifyDTO.getHotelId(), notifyDTO == null ? null : notifyDTO.getRoomUuid(),
                    notifyDTO == null ? null : notifyDTO.getRoomNo(), notifyDTO == null ? null : notifyDTO.getMac(), battery, rawHex);
            return;
        }

        BeancommRoomContext context = resolveRoomContext(notifyDTO);
        if (context == null || context.storeId == null || context.roomId == null) {
            log.warn("[BeancommCallback][B4][同步电量失败：无法定位房间][hotelId={}, roomUuid={}, roomNo={}, mac={}, power={}, rawHex={}]",
                    notifyDTO == null ? null : notifyDTO.getHotelId(), notifyDTO == null ? null : notifyDTO.getRoomUuid(),
                    notifyDTO == null ? null : notifyDTO.getRoomNo(), notifyDTO == null ? null : notifyDTO.getMac(), power, rawHex);
            return;
        }

        Long oldTenantId = TenantContextHolder.getTenantId();
        boolean oldIgnore = TenantContextHolder.isIgnore();
        try {
            // 外部 RCU 回调通常没有 tenant-id，请用 resolved store/room 精确条件更新，并忽略租户过滤。
            TenantContextHolder.setIgnore(true);
            int rows = roomMapper.update(null, new LambdaUpdateWrapper<RoomDO>()
                    .set(RoomDO::getPower, String.valueOf(power))
                    .eq(RoomDO::getId, context.roomId)
                    .eq(RoomDO::getStoreId, context.storeId)
                    .eq(RoomDO::getDeleted, false));
            log.info("[BeancommCallback][B4][同步房间电量][tenantId={}, storeId={}, roomId={}, roomNo={}, mac={}, power={}, eventUtcHex={}, rows={}]",
                    context.tenantId, context.storeId, context.roomId, context.roomNo,
                    notifyDTO == null ? null : notifyDTO.getMac(), power, eventUtcHex, rows);
        } catch (Exception e) {
            log.warn("[BeancommCallback][B4][同步房间电量异常][storeId={}, roomId={}, mac={}, power={}, error={}]",
                    context.storeId, context.roomId, notifyDTO == null ? null : notifyDTO.getMac(), power, e.getMessage(), e);
        } finally {
            TenantContextHolder.setTenantId(oldTenantId);
            TenantContextHolder.setIgnore(oldIgnore);
        }
    }

    private Integer normalizePower(Integer power) {
        if (power == null || power < 0 || power > 100 || power == 255) {
            return null;
        }
        return power;
    }

    /**
     * 根据 RCU 回调里的 hotel_id / room_uuid / room_no 反查本地门店和房间。
     *
     * <p>RCU 回调是外部免登录接口，请求头里通常没有 tenant-id；如果直接查 h_store / h_room，
     * MyBatis 多租户插件可能会按空租户过滤，导致 storeId、roomId 查不到，最终 Mongo 里的
     * tenant_id / store_id 为空，后台房间详情页自然查不到这条日志。</p>
     */
    private BeancommRoomContext resolveRoomContext(BeancommDeviceNotifyDTO notifyDTO) {
        BeancommRoomContext context = new BeancommRoomContext();
        context.roomNo = notifyDTO == null ? null : notifyDTO.getRoomNo();
        if (notifyDTO == null) {
            return context;
        }

        Long oldTenantId = TenantContextHolder.getTenantId();
        boolean oldIgnore = TenantContextHolder.isIgnore();
        try {
            // 外部 RCU 回调没有登录租户，必须忽略租户过滤做反查；最终写 Mongo 前再切回门店租户。
            TenantContextHolder.setIgnore(true);

            // 1. 最优先通过设备绑定表关联。RCU 手动上报里的 mac 是插卡取电/RCU 设备 MAC，
            //    h_room_device_bind.beancomm_mac 才是最准确的归属依据。
            RoomDeviceBindDO activeBind = findBestActiveBind(notifyDTO);
            if (activeBind != null) {
                StoreDO store = selectUsableStoreById(activeBind.getStoreId());
                RoomDO room = selectUsableRoomById(activeBind.getRoomId());
                if (store != null && room != null) {
                    return buildResolvedContext(notifyDTO, store, room, "设备绑定");
                }
                log.warn("[BeancommCallback][resolveRoomContext][设备绑定存在但门店/房间缺失][bindId={}, bindStoreId={}, bindRoomId={}, hotelId={}, roomUuid={}, roomNo={}, mac={}]",
                        activeBind.getId(), activeBind.getStoreId(), activeBind.getRoomId(),
                        notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getRoomNo(), notifyDTO.getMac());
            }

            // 2. 其次用 room_uuid / room_no 在房间表里反查。注意：不能先按 hotel_id 取第一家门店，
            //    因为测试/历史数据里可能多个 store 绑定同一个 beancomm_hotel_id。
            RoomDO room = findBestRoomByNotify(notifyDTO);
            if (room != null) {
                StoreDO store = selectUsableStoreById(room.getStoreId());
                if (store != null) {
                    return buildResolvedContext(notifyDTO, store, room, "房间映射");
                }
                log.warn("[BeancommCallback][resolveRoomContext][房间存在但门店缺失][roomId={}, roomStoreId={}, hotelId={}, roomUuid={}, roomNo={}, mac={}]",
                        room.getId(), room.getStoreId(), notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getRoomNo(), notifyDTO.getMac());
            }

            // 3. 最后才按 hotel_id 找门店兜底。这种情况下 roomId 可能为空，只能保证 storeId/tenantId 不为空。
            StoreDO store = findStoreByHotelId(notifyDTO.getHotelId());
            if (store == null) {
                log.warn("[BeancommCallback][resolveRoomContext][未找到门店][hotelId={}, roomUuid={}, roomNo={}, mac={}]",
                        notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getRoomNo(), notifyDTO.getMac());
                return context;
            }

            context.storeId = store.getId();
            context.storeCode = store.getCode();
            context.tenantId = store.getTenantId() == null ? null : store.getTenantId().longValue();
            log.warn("[BeancommCallback][resolveRoomContext][仅关联到门店未关联房间][tenantId={}, storeId={}, hotelId={}, roomUuid={}, roomNo={}, mac={}]",
                    context.tenantId, context.storeId, notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getRoomNo(), notifyDTO.getMac());
            return context;
        } finally {
            TenantContextHolder.setTenantId(oldTenantId);
            TenantContextHolder.setIgnore(oldIgnore);
        }
    }

    /**
     * 通过 h_room_device_bind 关联 RCU 回调设备。
     *
     * <p>当前问题的根因就是：之前只按 hotel_id 找门店，多个门店共用同一个 RCU hotel_id 时会命中错误门店，
     * 例如写入 Mongo 的 storeId=46，但房间页面查的是 storeId=47，自然查不到。</p>
     */
    private RoomDeviceBindDO findBestActiveBind(BeancommDeviceNotifyDTO notifyDTO) {
        String mac = cleanHex(notifyDTO.getMac());
        if (StrUtil.isBlank(mac)) {
            return null;
        }

        List<RoomDeviceBindDO> bindList = roomDeviceBindMapper.selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getDeleted, false)
                .and(item -> item.eq(RoomDeviceBindDO::getBeancommMac, mac)
                        .or().eq(RoomDeviceBindDO::getDeviceMac, mac)
                        .or().eq(RoomDeviceBindDO::getActiveDeviceMac, mac))
                .orderByDesc(RoomDeviceBindDO::getId)
                .last("LIMIT 20"));
        if (bindList == null || bindList.isEmpty()) {
            return null;
        }

        RoomDeviceBindDO best = null;
        int bestScore = Integer.MIN_VALUE;
        for (RoomDeviceBindDO bind : bindList) {
            int score = 0;
            if (StrUtil.equalsIgnoreCase(cleanHex(bind.getBeancommMac()), mac)) {
                score += 100;
            }
            if (StrUtil.equalsIgnoreCase(cleanHex(bind.getDeviceMac()), mac)) {
                score += 60;
            }
            if (StrUtil.equalsIgnoreCase(cleanHex(bind.getActiveDeviceMac()), mac)) {
                score += 50;
            }
            if (StrUtil.isNotBlank(notifyDTO.getType())
                    && StrUtil.equalsIgnoreCase(bind.getBeancommDeviceType(), notifyDTO.getType())) {
                score += 30;
            }

            StoreDO store = selectUsableStoreById(bind.getStoreId());
            RoomDO room = selectUsableRoomById(bind.getRoomId());
            if (store != null && notifyDTO.getHotelId() != null) {
                if (Objects.equals(store.getBeancommHotelId(), notifyDTO.getHotelId())) {
                    score += 80;
                } else if (store.getBeancommHotelId() != null) {
                    score -= 50;
                }
            }
            if (room != null) {
                if (StrUtil.isNotBlank(notifyDTO.getRoomUuid())
                        && StrUtil.equalsIgnoreCase(room.getBeancommRoomUuid(), notifyDTO.getRoomUuid())) {
                    score += 80;
                }
                if (roomNoMatches(room, notifyDTO.getRoomNo())) {
                    score += 40;
                }
            }

            if (score > bestScore) {
                bestScore = score;
                best = bind;
            }
        }
        return best;
    }

    /**
     * 通过房间映射查找最匹配的房间。优先 room_uuid，其次 room_no/num/nickNum，再用 hotel_id 给门店加权。
     */
    private RoomDO findBestRoomByNotify(BeancommDeviceNotifyDTO notifyDTO) {
        boolean hasRoomUuid = StrUtil.isNotBlank(notifyDTO.getRoomUuid());
        boolean hasRoomNo = StrUtil.isNotBlank(notifyDTO.getRoomNo());
        if (!hasRoomUuid && !hasRoomNo) {
            return null;
        }

        LambdaQueryWrapper<RoomDO> wrapper = new LambdaQueryWrapper<RoomDO>()
                .eq(RoomDO::getDeleted, false)
                .and(item -> {
                    boolean hasAny = false;
                    if (hasRoomUuid) {
                        item.eq(RoomDO::getBeancommRoomUuid, notifyDTO.getRoomUuid());
                        hasAny = true;
                    }
                    if (hasRoomNo) {
                        if (hasAny) {
                            item.or();
                        }
                        item.eq(RoomDO::getBeancommRoomNo, notifyDTO.getRoomNo())
                                .or().eq(RoomDO::getNum, notifyDTO.getRoomNo())
                                .or().eq(RoomDO::getNickNum, notifyDTO.getRoomNo());
                    }
                })
                .orderByDesc(RoomDO::getId)
                .last("LIMIT 50");

        List<RoomDO> roomList = roomMapper.selectList(wrapper);
        if (roomList == null || roomList.isEmpty()) {
            return null;
        }

        RoomDO best = null;
        int bestScore = Integer.MIN_VALUE;
        for (RoomDO room : roomList) {
            int score = 0;
            if (StrUtil.isNotBlank(notifyDTO.getRoomUuid())
                    && StrUtil.equalsIgnoreCase(room.getBeancommRoomUuid(), notifyDTO.getRoomUuid())) {
                score += 100;
            }
            if (roomNoMatches(room, notifyDTO.getRoomNo())) {
                score += 40;
            }
            StoreDO store = selectUsableStoreById(room.getStoreId());
            if (store != null && notifyDTO.getHotelId() != null) {
                if (Objects.equals(store.getBeancommHotelId(), notifyDTO.getHotelId())) {
                    score += 80;
                } else if (store.getBeancommHotelId() != null) {
                    score -= 50;
                }
            }
            if (score > bestScore) {
                bestScore = score;
                best = room;
            }
        }
        return best;
    }

    private boolean roomNoMatches(RoomDO room, String notifyRoomNo) {
        return room != null && StrUtil.isNotBlank(notifyRoomNo)
                && (StrUtil.equalsIgnoreCase(room.getBeancommRoomNo(), notifyRoomNo)
                || StrUtil.equalsIgnoreCase(room.getNum(), notifyRoomNo)
                || StrUtil.equalsIgnoreCase(room.getNickNum(), notifyRoomNo));
    }

    private StoreDO findStoreByHotelId(Long hotelId) {
        if (hotelId == null) {
            return null;
        }
        List<StoreDO> storeList = storeMapper.selectList(new LambdaQueryWrapper<StoreDO>()
                .eq(StoreDO::getBeancommHotelId, hotelId)
                .eq(StoreDO::getDeleted, false)
                .orderByDesc(StoreDO::getUpdateTime)
                .orderByDesc(StoreDO::getId)
                .last("LIMIT 20"));
        return storeList == null || storeList.isEmpty() ? null : storeList.get(0);
    }

    private StoreDO selectUsableStoreById(Long storeId) {
        if (storeId == null) {
            return null;
        }
        StoreDO store = storeMapper.selectById(storeId);
        return store == null || Boolean.TRUE.equals(store.getDeleted()) ? null : store;
    }

    private RoomDO selectUsableRoomById(Long roomId) {
        if (roomId == null) {
            return null;
        }
        RoomDO room = roomMapper.selectById(roomId);
        return room == null || Boolean.TRUE.equals(room.getDeleted()) ? null : room;
    }

    private BeancommRoomContext buildResolvedContext(BeancommDeviceNotifyDTO notifyDTO,
                                                     StoreDO store,
                                                     RoomDO room,
                                                     String resolveSource) {
        BeancommRoomContext context = new BeancommRoomContext();
        context.storeId = store.getId();
        context.storeCode = store.getCode();
        context.tenantId = store.getTenantId() == null ? null : store.getTenantId().longValue();
        context.roomId = room.getId();
        context.roomNo = StrUtil.blankToDefault(room.getNum(),
                StrUtil.blankToDefault(room.getNickNum(), StrUtil.blankToDefault(room.getBeancommRoomNo(), notifyDTO.getRoomNo())));

        log.info("[BeancommCallback][resolveRoomContext][关联成功][source={}, tenantId={}, storeId={}, roomId={}, roomNo={}, hotelId={}, roomUuid={}, notifyRoomNo={}, mac={}]",
                resolveSource, context.tenantId, context.storeId, context.roomId, context.roomNo,
                notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getRoomNo(), notifyDTO.getMac());
        return context;
    }

    /**
     * RCU 回调里的 notify.mac 是上报/透传通道设备 MAC，通常是插卡取电、干接点、网关或门锁模块；
     * 门锁日志“设备”列应该落真实主门锁 MAC，方便和 C 端/Profile 门锁日志统一筛选。
     */
    private String resolveDoorLockMacForCallbackLog(BeancommRoomContext context,
                                                    BeancommDeviceNotifyDTO notifyDTO) {
        if (context == null || context.storeId == null || context.roomId == null) {
            return null;
        }

        // 关键修复：回调 notify.mac 只是上报通道，不能直接当门锁 MAC。
        // 先按房间绑定优先找主门锁/真实门锁/门锁模块，最后才允许回退到“确实是门锁”的 notify 绑定。
        RoomDeviceBindDO doorLockBind = selectBestDoorLockBindForCallbackLog(context.storeId, context.roomId);
        String bindMac = cleanHex(macFromBind(doorLockBind));
        if (StrUtil.isNotBlank(bindMac)) {
            return bindMac;
        }

        String notifyMac = cleanHex(notifyDTO == null ? null : notifyDTO.getMac());
        if (StrUtil.isBlank(notifyMac)) {
            return null;
        }
        RoomDeviceBindDO notifyBind = roomDeviceBindMapper.selectOne(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, context.storeId)
                .eq(RoomDeviceBindDO::getRoomId, context.roomId)
                .eq(RoomDeviceBindDO::getDeleted, false)
                .and(w -> w.eq(RoomDeviceBindDO::getDeviceMac, notifyMac)
                        .or().eq(RoomDeviceBindDO::getActiveDeviceMac, notifyMac)
                        .or().eq(RoomDeviceBindDO::getBeancommMac, notifyMac))
                .last("LIMIT 1"));
        return isDoorLockLikeBind(notifyBind) ? notifyMac : null;
    }

    private RoomDeviceBindDO selectBestDoorLockBindForCallbackLog(Long storeId, Long roomId) {
        if (storeId == null || roomId == null) {
            return null;
        }

        RoomDeviceBindDO masterLockBind = roomDeviceBindMapper.selectOne(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .eq(RoomDeviceBindDO::getRoomId, roomId)
                .eq(RoomDeviceBindDO::getDeleted, false)
                .eq(RoomDeviceBindDO::getBindRole, BIND_ROLE_MASTER_LOCK)
                .orderByDesc(RoomDeviceBindDO::getPrimaryFlag)
                .orderByAsc(RoomDeviceBindDO::getPositionNo)
                .orderByDesc(RoomDeviceBindDO::getId)
                .last("LIMIT 1"));
        if (isUsableDoorLockBindForCallbackLog(masterLockBind)) {
            return masterLockBind;
        }

        RoomDeviceBindDO physicalLockBind = roomDeviceBindMapper.selectOne(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .eq(RoomDeviceBindDO::getRoomId, roomId)
                .eq(RoomDeviceBindDO::getDeleted, false)
                .eq(RoomDeviceBindDO::getDeviceType, DEVICE_TYPE_DOOR_LOCK)
                .orderByDesc(RoomDeviceBindDO::getPrimaryFlag)
                .orderByAsc(RoomDeviceBindDO::getPositionNo)
                .orderByDesc(RoomDeviceBindDO::getId)
                .last("LIMIT 1"));
        if (isUsableDoorLockBindForCallbackLog(physicalLockBind)) {
            return physicalLockBind;
        }

        RoomDeviceBindDO moduleBind = roomDeviceBindMapper.selectOne(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .eq(RoomDeviceBindDO::getRoomId, roomId)
                .eq(RoomDeviceBindDO::getDeleted, false)
                .and(w -> w.eq(RoomDeviceBindDO::getBindRole, BIND_ROLE_DOOR_LOCK_MODULE)
                        .or().eq(RoomDeviceBindDO::getDeviceType, DEVICE_TYPE_DOOR_LOCK_MODULE))
                .orderByDesc(RoomDeviceBindDO::getPrimaryFlag)
                .orderByAsc(RoomDeviceBindDO::getPositionNo)
                .orderByDesc(RoomDeviceBindDO::getId)
                .last("LIMIT 1"));
        if (isUsableDoorLockBindForCallbackLog(moduleBind)) {
            return moduleBind;
        }
        return null;
    }

    private boolean isUsableDoorLockBindForCallbackLog(RoomDeviceBindDO bind) {
        return bind != null && !isRcuTransportBind(bind) && StrUtil.isNotBlank(macFromBind(bind));
    }

    private boolean isDoorLockLikeBind(RoomDeviceBindDO bind) {
        if (bind == null || isRcuTransportBind(bind)) {
            return false;
        }
        String role = StrUtil.blankToDefault(bind.getBindRole(), "").trim().toUpperCase(Locale.ROOT);
        if (BIND_ROLE_MASTER_LOCK.equals(role) || BIND_ROLE_DOOR_LOCK_MODULE.equals(role)) {
            return true;
        }
        if (Objects.equals(bind.getDeviceType(), DEVICE_TYPE_DOOR_LOCK)
                || Objects.equals(bind.getDeviceType(), DEVICE_TYPE_DOOR_LOCK_MODULE)) {
            return true;
        }
        String type = StrUtil.blankToDefault(bind.getBeancommDeviceType(), "").trim().toLowerCase(Locale.ROOT);
        if (type.contains("door_lock") || type.equals("lock") || type.contains("lock_module")) {
            return true;
        }
        String name = StrUtil.blankToDefault(firstNotBlank(bind.getProductName(), bind.getBeancommDeviceName()), "").toLowerCase(Locale.ROOT);
        return name.contains("门锁") || name.contains("锁") || name.contains("lock");
    }

    private boolean isRcuTransportBind(RoomDeviceBindDO bind) {
        if (bind == null) {
            return false;
        }
        String role = StrUtil.blankToDefault(bind.getBindRole(), "").trim().toUpperCase(Locale.ROOT);
        String type = StrUtil.blankToDefault(bind.getBeancommDeviceType(), "").trim().toLowerCase(Locale.ROOT);
        Integer deviceType = bind.getDeviceType();
        return BIND_ROLE_POWER_SWITCH.equals(role)
                || BIND_ROLE_DRY_CONTACT.equals(role)
                || BIND_ROLE_GATEWAY.equals(role)
                || Objects.equals(deviceType, DEVICE_TYPE_DRY_CONTACT)
                || Objects.equals(deviceType, DEVICE_TYPE_POWER_SWITCH)
                || Objects.equals(deviceType, DEVICE_TYPE_GATEWAY)
                || BEANCOMM_TYPE_PLUG_CARD.equals(type)
                || BEANCOMM_TYPE_DRY_CONTACT.equals(type)
                || BEANCOMM_TYPE_GATEWAY.equals(type);
    }

    private String macFromBind(RoomDeviceBindDO bind) {
        return bind == null ? null : firstNotBlank(bind.getDeviceMac(), bind.getActiveDeviceMac(), bind.getBeancommMac());
    }

    private String firstNotBlank(String... values) {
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

    /**
     * 使用反查到的门店租户写入 MongoDB。
     *
     * <p>后台房间详情页查询 Mongo 时会按当前登录租户追加 tenant_id 条件；
     * 因此 RCU 回调写入时必须补上门店所属 tenant_id，否则数据即使入库，也会被后台查询过滤掉。</p>
     */
    private void createLogWithResolvedTenant(BeancommRoomContext context, LogSaveReqVO logVO) {
        Long oldTenantId = TenantContextHolder.getTenantId();
        boolean oldIgnore = TenantContextHolder.isIgnore();
        try {
            if (context != null && context.tenantId != null) {
                TenantContextHolder.setTenantId(context.tenantId);
                TenantContextHolder.setIgnore(false);
            }
            Long id = logService.createLog(logVO);
            log.info("[BeancommCallback][saveBeancommPassthroughLog][写入Mongo门锁日志成功][id={}, tenantId={}, storeId={}, roomId={}, roomNo={}, deviceMac={}, cmd={}, messageId={}, lockEventTime={}]",
                    id,
                    context == null ? null : context.tenantId,
                    logVO.getStoreId(), logVO.getDeviceId(), logVO.getRoom(), logVO.getDeviceMac(),
                    logVO.getCmd(), logVO.getMessageId(), logVO.getLockEventTime());
        } finally {
            TenantContextHolder.setTenantId(oldTenantId);
            TenantContextHolder.setIgnore(oldIgnore);
        }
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
            case "0C": return "离合延时暂时关闭";
            case "0D": return "离合自动关闭";
            case "0E": return "离合电机开启";
            case "0F": return "门磁开关舌-开";
            case "10": return "门磁开关舌-关";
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
        private Long tenantId;
        private Long storeId;
        private String storeCode;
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
            return "楼层标识错误";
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
            return "房号不匹配-离线制卡";
        }
        if ("F2".equalsIgnoreCase(code)) {
            return "房号对应MAC不匹配";
        }
        if ("F3".equalsIgnoreCase(code)) {
            return "离线基准ID过期";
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
