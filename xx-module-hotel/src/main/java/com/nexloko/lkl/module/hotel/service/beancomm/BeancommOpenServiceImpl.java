package com.nexloko.lkl.module.hotel.service.beancomm;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommDeviceControlReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommDevicePassthroughReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommDoorLockPassthroughReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommPlugCardControlReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommRemoteControlRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LogSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.service.beancomm.dto.BeancommOpenResponse;
import com.nexloko.lkl.module.hotel.service.beancomm.dto.BeancommRoomControlReqDTO;
import com.nexloko.lkl.module.hotel.service.beancomm.dto.BeancommRoomLocateReqDTO;
import com.nexloko.lkl.module.hotel.service.beancomm.dto.BeancommRoomStatusDTO;
import com.nexloko.lkl.module.hotel.enums.log.LockLogPlatformConstants;
import com.nexloko.lkl.module.hotel.service.log.LogService;
import com.nexloko.lkl.module.hotel.service.log.UnifiedLockLogService;
import com.nexloko.lkl.module.hotel.service.iot.gatewaylog.GatewayAuditContextResolver;
import com.nexloko.lkl.module.hotel.util.LockUtil2;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * RCU网关设备控制服务。
 *
 * 说明：
 * 1. 控制时优先使用 h_room_device_bind.beancomm_mac，且统一小写，避免 RCU 网关按 MAC 精确匹配时返回 34001 未找到设备；
 * 2. 通用接口支持文档明确的 /room/control action；
 * 3. 网关、门磁这类状态设备默认只展示/查状态，不允许控制。
 */
@Slf4j
@Service
@Validated
public class BeancommOpenServiceImpl implements BeancommOpenService {

    private static final String BEANCOMM_TYPE_PLUG_CARD = "plug_card";
    private static final String BEANCOMM_TYPE_DRY_CONTACT = "dry_contact";
    private static final String BEANCOMM_TYPE_GATEWAY = "gateway";
    private static final String ACTION_TURN_ON = "turn_on";
    private static final String ACTION_TURN_OFF = "turn_off";
    private static final String ACTION_PASSTHROUGH = "passthrough";
    private static final String BIND_ROLE_POWER_SWITCH = "POWER_SWITCH";
    private static final String BIND_ROLE_DRY_CONTACT = "DRY_CONTACT";
    private static final String BIND_ROLE_MASTER_LOCK = "MASTER_LOCK";
    private static final String BIND_ROLE_DOOR_LOCK_MODULE = "DOOR_LOCK_MODULE";
    private static final String BIND_ROLE_GATEWAY = "GATEWAY";
    private static final int DEVICE_TYPE_DOOR_LOCK = 1;
    private static final int DEVICE_TYPE_DRY_CONTACT = 2;
    private static final int DEVICE_TYPE_DOOR_LOCK_MODULE = 3;
    private static final int DEVICE_TYPE_POWER_SWITCH = 4;
    private static final int DEVICE_TYPE_GATEWAY = 7;
    /** 前端新传值：普通开门。 */
    private static final String COMMAND_NORMAL_OPEN = "normal";
    /** 前端新传值：应急开门。 */
    private static final String COMMAND_EMERGENCY_OPEN = "emergency";
    /** 兼容上一版旧 open 入参，统一按普通开门处理。 */
    private static final String COMMAND_OPEN = "open";
    /** 旧关门入参只保留识别，不再允许透传下发。 */
    private static final String COMMAND_CLOSE = "close";
    /** 10B A4 干接点普通开门功能模式。 */
    private static final String A4_NORMAL_OPEN_FUNCTION_MODE = "0D";
    /** 10B A4 干接点应急开门功能模式。 */
    private static final String A4_EMERGENCY_OPEN_FUNCTION_MODE = "0E";
    /** 旧完整 A4 开锁功能模式，只在 legacy 方法中保留。 */
    private static final String A4_OPEN_FUNCTION_MODE = "02";
    /** 旧完整 A4 关锁功能模式，只在 legacy 方法中保留。 */
    private static final String A4_CLOSE_FUNCTION_MODE = "04";
    private static final String A4_DEFAULT_BUILD_NUM = "00";
    private static final String A4_DEFAULT_FLOOR_NUM = "0000";
    private static final String A4_DEFAULT_BASE_ID = "00000000";
    private static final int A4_DEFAULT_VALID_SECONDS = 60;
    private static final int PASSTHROUGH_MAX_HEX_LENGTH = 24;
    /** 翼数网关 A0 对时小指令：payload.data 固定 9 字节，也就是 18 个 HEX 字符。 */
    private static final int GATEWAY_TIME_SYNC_MAX_BYTES = 9;
    /** A0 对时和 A4 开锁之间预留时间，避免 RCU/门锁还在处理对时时，A4 紧跟着被丢弃。 */
    private static final long A0_TO_A4_INTERVAL_MILLIS = 1500L;
    /** PC 端可等待 B1；C 端只等 A4 /room/control code=0，B1/B4 异步入日志即可。 */
    private static final long RCU_A4_FIRST_ACK_WAIT_MILLIS = 8500L;
    private static final long RCU_A4_C_CLIENT_ACK_WAIT_MILLIS = 2000L;
    /** 首次未收到 B1 时自动重发 A4 后，再等待 B1 的时间。 */
    private static final long RCU_A4_RETRY_ACK_WAIT_MILLIS = 3200L;
    /**
     * RCU 开锁严禁自动重发 A4。
     *
     * 说明：A4 是真实开门动作指令，翼数云 code=0 只表示云端接收成功，B1/B5 物理记录可能延迟回调。
     * 之前在未及时匹配 B1 时自动重发一次 A4，会导致同一次 C端网络开锁/PC普通开门/PC应急开门真实触发两次开锁。
     * 因此这里固定为 0：只下发一次 A4，B1/B5 只用于后续日志纠正和真实动作确认，不再驱动二次开门。
     */
    private static final int RCU_A4_MAX_RETRY_TIMES = 0;
    /** 新透传开门协议：payload.data 固定 10 字节，也就是 20 个 HEX 字符。 */
    private static final int PLUG_CARD_PASSTHROUGH_MAX_BYTES = 10;
    /** 日志展示使用北京时间，避免页面继续看到 UTC HEX。 */
    private static final DateTimeFormatter BEIJING_DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /**
     * 插卡取电/干接点透传开门当前默认使用图片协议中的 10B A4 干接点开门帧。
     * 原 20 字节完整 A4 指令逻辑保留在 resolvePlugCardPassthroughDataLegacyFullA4(...)，不删除，便于回退或对比。
     */
    private static final String PLUG_CARD_PASSTHROUGH_PROTOCOL_A0_TIME_SYNC_9 = "A0_TIME_SYNC_9";
    private static final String PLUG_CARD_PASSTHROUGH_PROTOCOL_A4_OPEN_10 = "A4_DRY_CONTACT_OPEN_10";
    private static final String PLUG_CARD_PASSTHROUGH_PROTOCOL_A4_FULL_LEGACY = "A4_FULL_20_LEGACY";

    private static final Set<String> READ_ONLY_TYPES = new HashSet<>(Arrays.asList(
            "gateway", "door_sensor", "human_sensor", "sensor", "body_sensor"
    ));

    private static final Set<String> SUPPORTED_ACTIONS = new HashSet<>(Arrays.asList(
            "execute_scene",
            "turn_on", "turn_off", "trun_off",
            "open_curtain", "close_curtain", "stop_curtain",
            "set_brightness", "increase_brightness", "decrease_brightness",
            "set_colour_temperature", "increase_colour_temperature", "decrease_colour_temperature",
            "set_sub_brightness", "increase_sub_brightness", "decrease_sub_brightness",
            "set_ac_temperature", "increase_ac_temperature", "decrease_ac_temperature",
            "set_ac_mode", "set_fan_speed"
    ));

    /** RCU / 房态接口里常见的电量字段名。 */
    private static final Set<String> POWER_STATUS_KEYS = new HashSet<>(Arrays.asList(
            "power", "powerText", "battery", "battery_level", "batteryLevel", "batteryPercent", "battery_percent",
            "electricity", "electric_quantity", "electricQuantity", "remain_power", "remainPower",
            "remaining_power", "remainingPower", "soc"
    ));

    /**
     * 翼数 RCU 门锁开锁回包 B4：11B = B4(1B) + 指令序号(3B) + 执行结果(1B)
     * + 剩余电量(1B) + 固件版本(1B) + 发生时间(4B)。
     * 所以剩余电量在第 6 个字节，HEX 下标为 10~12。
     */
    private static final int RCU_B4_FRAME_HEX_LENGTH = 22;
    private static final int RCU_B4_POWER_HEX_START = 10;
    private static final int RCU_B4_POWER_HEX_END = 12;
    private static final Set<String> RCU_RAW_PACKET_KEYS = new HashSet<>(Arrays.asList(
            "data", "rawData", "raw_data", "raw", "hex", "packet", "frame",
            "payload", "content", "contentStr", "reply", "replyData", "responseData",
            "resultData", "notifyData", "messageData"
    ));

    private long getRcuAckWaitMillis(String platformSource) {
        String source = StrUtil.trimToEmpty(platformSource);
        if (LockLogPlatformConstants.PLATFORM_C_CLIENT_RCU.equalsIgnoreCase(source)) {
            return RCU_A4_C_CLIENT_ACK_WAIT_MILLIS;
        }
        return RCU_A4_FIRST_ACK_WAIT_MILLIS;
    }

    @Resource
    private BeancommOpenClient beancommOpenClient;

    @Resource
    private BeancommRcuOpenAckService beancommRcuOpenAckService;

    @Resource
    private LogService logService;
    @Resource
    private UnifiedLockLogService unifiedLockLogService;
    @Resource
    private StoreMapper storeMapper;
    @Resource
    private RoomMapper roomMapper;
    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;
    @Resource
    private LiveOrderMapper liveOrderMapper;

    @Override
    public BeancommRemoteControlRespVO controlDevice(BeancommDeviceControlReqVO reqVO) {
        DeviceControlContext ctx = buildAndCheckDeviceContext(reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getBindId(), reqVO.getOrderId());
        String action = normalizeAction(reqVO.getAction());
        validateDeviceAction(ctx, action);

        Map<String, Object> payload = normalizePayload(action, reqVO.getPayload());

        BeancommRoomControlReqDTO request = new BeancommRoomControlReqDTO();
        fillRoomLocate(request, ctx);
        request.setAction(action);
        request.setMac(ctx.deviceMac);
        request.setPayload(payload);

        String passthroughHex = ACTION_PASSTHROUGH.equals(action) ? String.valueOf(payload.get("data")) : null;
        String passthroughTraceId = passthroughHex == null ? null : buildPassthroughTraceId(ctx, passthroughHex);

        log.info("[BeancommOpenService][controlDevice][下发前][storeId={}, roomId={}, bindId={}, orderId={}, hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}, action={}, traceId={}, payload={}]",
                reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), reqVO.getOrderId(), ctx.store.getBeancommHotelId(),
                ctx.room.getBeancommRoomUuid(), getRoomNoForSend(ctx.room), ctx.bind.getBeancommDeviceType(), ctx.deviceMac, action, passthroughTraceId, JsonUtils.toJsonString(payload));
        LocalDateTime attemptTime = nowBeijingTime();
        BeancommOpenResponse<Object> openResp;
        try {
            openResp = beancommOpenClient.post("/room/control", request, Object.class);
        } catch (Exception e) {
            log.info("[BeancommOpenService][controlDevice][下发异常][storeId={}, roomId={}, bindId={}, type={}, mac={}, action={}, traceId={}, payload={}, error={}]",
                    reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), ctx.bind.getBeancommDeviceType(), ctx.deviceMac,
                    action, passthroughTraceId, JsonUtils.toJsonString(payload), e.getMessage(), e);
            saveDirectPassthroughLog(ctx, passthroughHex, attemptTime);
            throw e;
        }
        saveDirectPassthroughLog(ctx, passthroughHex, attemptTime);
        log.info("[BeancommOpenService][controlDevice][下发成功][storeId={}, roomId={}, bindId={}, type={}, mac={}, action={}, traceId={}, response={}]",
                reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), ctx.bind.getBeancommDeviceType(), ctx.deviceMac, action, passthroughTraceId, JsonUtils.toJsonString(openResp));

        Map<String, Object> responsePayload = new LinkedHashMap<>(payload);
        if (ACTION_PASSTHROUGH.equals(action)) {
            responsePayload.put("traceId", passthroughTraceId);
            responsePayload.put("beancommResponse", openResp);
            responsePayload.put("changeMessage", buildPassthroughChangeMessage(ctx, payload));
        }

        BeancommRemoteControlRespVO respVO = buildBaseResp(ctx);
        respVO.setSuccess(true);
        respVO.setAction(action);
        respVO.setPayload(responsePayload);
        respVO.setMessage(ACTION_PASSTHROUGH.equals(action)
                ? "RCU网关" + getBeancommDeviceTypeName(ctx) + "透传指令已下发，RCU网关已返回成功"
                : "RCU网关设备控制指令已下发");

        refreshRoomPowerFromRcuOpenResponse(ctx, openResp, respVO, responsePayload);

        Exception statusException = null;
        try {
            BeancommRemoteControlRespVO latest = getDeviceStatus(reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), reqVO.getOrderId());
            respVO.setStatus(latest.getStatus());
            copyLatestPower(respVO, latest);
        } catch (Exception e) {
            statusException = e;
            log.warn("[BeancommOpenService][controlDevice][控制成功，但查询最新状态失败][storeId={}, roomId={}, bindId={}]",
                    reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), e);
        }

        if (ACTION_PASSTHROUGH.equals(action)) {
            log.info("[BeancommOpenService][controlDevice][透传回传][storeId={}, roomId={}, bindId={}, type={}, mac={}, traceId={}, response={}, changeMessage={}, status={}, statusQueryError={}]",
                    reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), ctx.bind.getBeancommDeviceType(), ctx.deviceMac,
                    passthroughTraceId, JsonUtils.toJsonString(openResp), JsonUtils.toJsonString(buildPassthroughChangeMessage(ctx, payload)),
                    JsonUtils.toJsonString(respVO.getStatus()), statusException == null ? null : statusException.getMessage());
        }

        return respVO;
    }

    @Override
    public BeancommRemoteControlRespVO controlDevicePassthrough(BeancommDevicePassthroughReqVO reqVO) {
        DeviceControlContext ctx = buildAndCheckDeviceContext(reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getBindId(), reqVO.getOrderId());
        validatePlugCardPassthroughTarget(ctx);

        String command = normalizePlugCardPassthroughCommand(reqVO.getCommand());
        String commandName = getPlugCardOpenCommandName(command);
        // 点击普通开门/应急开门时，先生成并下发 A0 对时，再生成并下发 A4 开锁。
        DoorLockA0Command a0Command = resolveA0TimeSyncData(ctx, null);
        DoorLockA4Command a4Command = resolvePlugCardPassthroughData(ctx, command);
        int timeSyncBytes = countHexBytes(a0Command.commandHex);
        if (timeSyncBytes != GATEWAY_TIME_SYNC_MAX_BYTES) {
            throw ServiceExceptionUtil.exception0(1_002_090_131,
                    "翼数网关A0对时指令必须是 9 字节：实际 " + timeSyncBytes + " 字节，data=" + a0Command.commandHex);
        }
        int commandBytes = countHexBytes(a4Command.commandHex);
        if (commandBytes != PLUG_CARD_PASSTHROUGH_MAX_BYTES) {
            throw ServiceExceptionUtil.exception0(1_002_090_130,
                    "干接点透传开门指令必须是 10 字节：实际 " + commandBytes + " 字节，data=" + a4Command.commandHex);
        }
        String traceId = buildPassthroughTraceId(ctx, a4Command.commandHex);

        Map<String, Object> timeSyncPayload = new LinkedHashMap<>();
        timeSyncPayload.put("data", a0Command.commandHex);
        BeancommRoomControlReqDTO timeSyncRequest = buildBeancommPassthroughRequest(ctx, timeSyncPayload);

        Map<String, Object> requestPayload = new LinkedHashMap<>();
        requestPayload.put("data", a4Command.commandHex);
        BeancommRoomControlReqDTO request = buildBeancommPassthroughRequest(ctx, requestPayload);

        log.info("[BeancommOpenService][controlPlugCardPassthrough][A0对时下发前][storeId={}, roomId={}, bindId={}, orderId={}, command={}, commandName={}, hotelId={}, roomUuid={}, roomNo={}, plugCardType={}, plugCardMac={}, action={}, traceId={}, protocol={}, timeSyncBytes={}, timeSyncMessageId={}, timeSyncUtc={}, data={}, request={}]",
                reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), reqVO.getOrderId(), command, commandName, ctx.store.getBeancommHotelId(),
                ctx.room.getBeancommRoomUuid(), getRoomNoForSend(ctx.room), ctx.bind.getBeancommDeviceType(), ctx.deviceMac, ACTION_PASSTHROUGH,
                traceId, a0Command.protocolMode, timeSyncBytes, a0Command.messageId, a0Command.utcTime,
                a0Command.commandHex, JsonUtils.toJsonString(timeSyncRequest));

        log.info("[BeancommOpenService][controlPlugCardPassthrough][A4开锁下发准备][storeId={}, roomId={}, bindId={}, orderId={}, command={}, commandName={}, hotelId={}, roomUuid={}, roomNo={}, plugCardType={}, plugCardMac={}, action={}, traceId={}, protocol={}, commandBytes={}, messageId={}, functionMode={}, validUtc={}, data={}, request={}]",
                reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), reqVO.getOrderId(), command, commandName, ctx.store.getBeancommHotelId(),
                ctx.room.getBeancommRoomUuid(), getRoomNoForSend(ctx.room), ctx.bind.getBeancommDeviceType(), ctx.deviceMac, ACTION_PASSTHROUGH,
                traceId, a4Command.protocolMode, commandBytes, a4Command.messageId, a4Command.functionMode, a4Command.validUtcTime,
                a4Command.commandHex, JsonUtils.toJsonString(request));

        // 门锁发生时间不能取 A4 validUtc。validUtc 是“指令有效期截止时间”，通常是当前时间 + 10 秒，
        // 会晚于服务器响应时间。下发日志没有门锁回包里的真实事件 UTC，因此这里记录“后台触发下发的时间”，
        // 它一定早于 RCU 网关返回后写入 MongoDB 的响应时间；真正的门锁执行时间以后以 B4/B5 回包为准。
        LocalDateTime commandTriggerTime = nowBeijingTime();
        String targetName = getBeancommDeviceTypeName(ctx) + "透传";

        BeancommOpenResponse<Object> timeSyncResp;
        try {
            timeSyncResp = beancommOpenClient.post("/room/control", timeSyncRequest, Object.class);
        } catch (Exception e) {
            log.info("[BeancommOpenService][controlPlugCardPassthrough][A0对时下发异常][storeId={}, roomId={}, bindId={}, command={}, commandName={}, plugCardMac={}, traceId={}, data={}, request={}, error={}]",
                    reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), command, commandName, ctx.deviceMac, traceId,
                    a0Command.commandHex, JsonUtils.toJsonString(timeSyncRequest), e.getMessage(), e);
            saveBeancommTimeSyncCommandLog(ctx, a0Command, null, targetName, commandTriggerTime,
                    reqVO.getPlatformSource(), reqVO.getUploadUser());
            throw e;
        }
        saveBeancommTimeSyncCommandLog(ctx, a0Command, timeSyncResp, targetName, commandTriggerTime,
                reqVO.getPlatformSource(), reqVO.getUploadUser());
        log.info("[BeancommOpenService][controlPlugCardPassthrough][A0对时RCU网关返回][storeId={}, roomId={}, bindId={}, command={}, commandName={}, plugCardMac={}, traceId={}, response={}]",
                reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), command, commandName, ctx.deviceMac, traceId, JsonUtils.toJsonString(timeSyncResp));

        sleepBetweenA0AndA4(ctx, command, commandName, a0Command.commandHex, a4Command.commandHex, traceId);

        String rcuAckWaitKey = registerRcuA4AckWait(ctx, commandName, a4Command, reqVO.getPlatformSource(), reqVO.getUploadUser(), traceId);

        LocalDateTime a4AttemptTime = nowBeijingTime();
        BeancommOpenResponse<Object> openResp;
        try {
            openResp = beancommOpenClient.post("/room/control", request, Object.class);
        } catch (Exception e) {
            log.info("[BeancommOpenService][controlPlugCardPassthrough][A4开锁下发异常][storeId={}, roomId={}, bindId={}, command={}, commandName={}, plugCardMac={}, traceId={}, data={}, request={}, error={}]",
                    reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), command, commandName, ctx.deviceMac, traceId,
                    a4Command.commandHex, JsonUtils.toJsonString(request), e.getMessage(), e);
            saveBeancommDownCommandLog(ctx, commandName, a4Command, null, targetName, a4AttemptTime,
                    reqVO.getPlatformSource(), reqVO.getUploadUser());
            throw e;
        }

        Map<String, Object> changeMessage = buildPassthroughChangeMessage(ctx, requestPayload);
        log.info("[BeancommOpenService][controlPlugCardPassthrough][A4开锁RCU网关返回][storeId={}, roomId={}, bindId={}, command={}, commandName={}, plugCardMac={}, traceId={}, response={}]",
                reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), command, commandName, ctx.deviceMac, traceId, JsonUtils.toJsonString(openResp));
        log.info("[BeancommOpenService][controlPlugCardPassthrough][回传消息][storeId={}, roomId={}, bindId={}, command={}, commandName={}, plugCardMac={}, traceId={}, message={}]",
                reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), command, commandName, ctx.deviceMac, traceId, JsonUtils.toJsonString(changeMessage));
        saveBeancommDownCommandLog(ctx, commandName, a4Command, openResp, targetName, a4AttemptTime,
                reqVO.getPlatformSource(), reqVO.getUploadUser());

        boolean cClientSubmissionOnly = LockLogPlatformConstants.PLATFORM_C_CLIENT_RCU.equalsIgnoreCase(
                StrUtil.trimToEmpty(reqVO.getPlatformSource()));
        BeancommRcuOpenAckService.AckResult rcuAck = cClientSubmissionOnly ? null
                : beancommRcuOpenAckService.awaitA4Ack(rcuAckWaitKey, getRcuAckWaitMillis(reqVO.getPlatformSource()));
        int retryCount = 0;
        BeancommOpenResponse<Object> retryResp = null;
        if (rcuAck == null && RCU_A4_MAX_RETRY_TIMES > 0) {
            retryCount = 1;
            log.warn("[BeancommOpenService][controlPlugCardPassthrough][首次A4后未匹配到B1执行记录，自动重发一次A4][storeId={}, roomId={}, bindId={}, command={}, commandName={}, plugCardMac={}, traceId={}, waitKey={}, messageId={}, data={}]",
                    reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), command, commandName, ctx.deviceMac, traceId,
                    rcuAckWaitKey, a4Command.messageId, a4Command.commandHex);
            retryResp = beancommOpenClient.post("/room/control", request, Object.class);
            saveBeancommDownCommandLog(ctx, commandName, a4Command, retryResp, targetName, nowBeijingTime(),
                    reqVO.getPlatformSource(), reqVO.getUploadUser(), retryCount);
            log.info("[BeancommOpenService][controlPlugCardPassthrough][A4重发RCU网关返回][storeId={}, roomId={}, bindId={}, command={}, commandName={}, plugCardMac={}, traceId={}, retryCount={}, response={}]",
                    reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), command, commandName, ctx.deviceMac, traceId, retryCount, JsonUtils.toJsonString(retryResp));
            rcuAck = beancommRcuOpenAckService.awaitA4Ack(rcuAckWaitKey, RCU_A4_RETRY_ACK_WAIT_MILLIS);
        }

        BeancommRemoteControlRespVO respVO = buildBaseResp(ctx);
        respVO.setSuccess(rcuAck != null && rcuAck.isSuccess());
        respVO.setAction(ACTION_PASSTHROUGH);

        Map<String, Object> responsePayload = new LinkedHashMap<>(requestPayload);
        responsePayload.put("command", command);
        responsePayload.put("commandName", commandName);
        responsePayload.put("timeSyncData", a0Command.commandHex);
        responsePayload.put("timeSyncProtocolMode", a0Command.protocolMode);
        responsePayload.put("timeSyncBytes", timeSyncBytes);
        responsePayload.put("timeSyncMessageId", a0Command.messageId);
        responsePayload.put("timeSyncUtc", a0Command.utcTime);
        responsePayload.put("timeSyncTime", formatA0UtcTime(a0Command.utcTime));
        responsePayload.put("timeSyncRequest", timeSyncRequest);
        responsePayload.put("timeSyncBeancommResponse", timeSyncResp);
        responsePayload.put("protocolMode", a4Command.protocolMode);
        responsePayload.put("commandBytes", commandBytes);
        responsePayload.put("maxBytes", PLUG_CARD_PASSTHROUGH_MAX_BYTES);
        responsePayload.put("traceId", traceId);
        responsePayload.put("messageId", a4Command.messageId);
        responsePayload.put("functionMode", a4Command.functionMode);
        responsePayload.put("validUtc", a4Command.validUtcTime);
        responsePayload.put("validSeconds", a4Command.validSeconds);
        responsePayload.put("request", request);
        responsePayload.put("beancommResponse", openResp);
        responsePayload.put("retryCount", retryCount);
        responsePayload.put("retryBeancommResponse", retryResp);
        responsePayload.put("rcuAckWaitKey", rcuAckWaitKey);
        putRcuAckResult(responsePayload, rcuAck);
        if (cClientSubmissionOnly) {
            responsePayload.put("commandAccepted", true); // 已收到 A4 的 /room/control code=0
            responsePayload.put("commandSent", true);
            responsePayload.put("rcuAckPending", true); // B1/B4 异步记录，不参与 C 端页面完成条件
        }
        responsePayload.put("changeMessage", changeMessage);
        respVO.setPayload(responsePayload);
        applyRcuAckResult(respVO, targetName, commandName, rcuAck, retryCount);

        // C端发送前已经做过真实在线状态校验；发送后不再同步查询以免超出小程序等待时间。
        if (!cClientSubmissionOnly) {
            try {
                BeancommRemoteControlRespVO latest = getDeviceStatus(reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), reqVO.getOrderId());
                respVO.setStatus(latest.getStatus());
                copyLatestPower(respVO, latest);
                log.info("[BeancommOpenService][controlPlugCardPassthrough][状态回查成功][storeId={}, roomId={}, bindId={}, command={}, commandName={}, plugCardMac={}, traceId={}, status={}]",
                        reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), command, commandName, ctx.deviceMac, traceId, JsonUtils.toJsonString(latest.getStatus()));
            } catch (Exception e) {
                log.info("[BeancommOpenService][controlPlugCardPassthrough][状态回查失败][storeId={}, roomId={}, bindId={}, command={}, commandName={}, plugCardMac={}, traceId={}, error={}]",
                        reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), command, commandName, ctx.deviceMac, traceId, e.getMessage(), e);
            }
        }
        fillPowerFromRoom(ctx, respVO);
        return respVO;
    }

    @Override
    public BeancommRemoteControlRespVO getDeviceStatus(Long storeId, Long roomId, Long bindId, Long orderId) {
        DeviceControlContext ctx = buildAndCheckDeviceContext(storeId, roomId, bindId, orderId);

        BeancommRoomLocateReqDTO request = new BeancommRoomLocateReqDTO();
        fillRoomLocate(request, ctx);

        log.info("[BeancommOpenService][getDeviceStatus][查询状态][storeId={}, roomId={}, bindId={}, hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}]",
                storeId, ctx.room.getId(), ctx.bind.getId(), ctx.store.getBeancommHotelId(), ctx.room.getBeancommRoomUuid(),
                getRoomNoForSend(ctx.room), ctx.bind.getBeancommDeviceType(), ctx.deviceMac);
        BeancommOpenResponse<Object> openResp = beancommOpenClient.post("/room/status", request, Object.class);
        List<BeancommRoomStatusDTO> statusList = JsonUtils.convertObject(openResp.getData(), new TypeReference<List<BeancommRoomStatusDTO>>() {});
        BeancommRoomStatusDTO target = findTargetStatus(statusList, ctx);

        BeancommRemoteControlRespVO respVO = buildBaseResp(ctx);
        respVO.setSuccess(true);
        respVO.setAction("status");
        if (target == null) {
            respVO.setMessage("未查询到该 RCU 设备状态，请确认房间设备同步关系");
            Map<String, Object> status = new LinkedHashMap<>();
            status.put("_beancommOnline", false);
            status.put("_beancommStatusMissing", true);
            respVO.setStatus(status);
        } else {
            respVO.setMessage("查询成功");
            Map<String, Object> status = target.getStatus() == null
                    ? new LinkedHashMap<>()
                    : new LinkedHashMap<>(target.getStatus());
            // 把翼数 /room/status 顶层 online 一并透传给上层。
            // 这样 C端网络开锁可以区分：
            // 1）A0/A4 已下发但 B1/B4 回包延迟：online=true，不弹密码；
            // 2）设备真实离线：online=false，才进入密码/蓝牙兜底。
            status.put("_beancommOnline", target.getOnline());
            status.put("_beancommMac", target.getMac());
            status.put("_beancommType", target.getType());
            respVO.setStatus(status);
            refreshRoomPowerFromStatus(ctx, target.getStatus(), respVO);
        }
        fillPowerFromRoom(ctx, respVO);
        return respVO;
    }

    @Override
    public BeancommRemoteControlRespVO controlPlugCard(BeancommPlugCardControlReqVO reqVO) {
        DeviceControlContext ctx = buildAndCheckPlugCardContext(reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getOrderId(), reqVO.getPositionNo());
        String action = Boolean.TRUE.equals(reqVO.getOn()) ? ACTION_TURN_ON : ACTION_TURN_OFF;

        BeancommDeviceControlReqVO genericReq = new BeancommDeviceControlReqVO();
        genericReq.setStoreId(reqVO.getStoreId());
        genericReq.setRoomId(ctx.room.getId());
        genericReq.setOrderId(reqVO.getOrderId());
        genericReq.setBindId(ctx.bind.getId());
        genericReq.setAction(action);
        genericReq.setPayload(Collections.emptyMap());
        BeancommRemoteControlRespVO respVO = controlDevice(genericReq);
        respVO.setMessage(Boolean.TRUE.equals(reqVO.getOn()) ? "远程通电指令已下发" : "远程断电指令已下发");
        return respVO;
    }

    @Override
    public BeancommRemoteControlRespVO getPlugCardStatus(Long storeId, Long roomId, Long orderId, Integer positionNo) {
        DeviceControlContext ctx = buildAndCheckPlugCardContext(storeId, roomId, orderId, positionNo);
        return getDeviceStatus(storeId, ctx.room.getId(), ctx.bind.getId(), orderId);
    }

    @Override
    public BeancommRemoteControlRespVO controlDoorLockPassthrough(BeancommDoorLockPassthroughReqVO reqVO) {
        DeviceControlContext ctx = buildAndCheckDeviceContext(reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getBindId(), reqVO.getOrderId());

        String command = normalizePlugCardPassthroughCommand(reqVO.getCommand());
        String commandName = getPlugCardOpenCommandName(command);
        // 门锁模块直连透传同样按翼数网关小指令要求：点击开锁先下发 A0 对时，再下发 A4 开锁。
        DoorLockA0Command timeSyncCommand = resolveA0TimeSyncData(ctx, reqVO.getLockMac());
        DoorLockA4Command doorLockA4Command = resolveDoorLockPassthroughData(ctx, reqVO, command);
        int timeSyncBytes = countHexBytes(timeSyncCommand.commandHex);
        if (timeSyncBytes != GATEWAY_TIME_SYNC_MAX_BYTES) {
            throw ServiceExceptionUtil.exception0(1_002_090_131,
                    "翼数网关A0对时指令必须是 9 字节：实际 " + timeSyncBytes + " 字节，data=" + timeSyncCommand.commandHex);
        }
        int commandBytes = countHexBytes(doorLockA4Command.commandHex);
        if (StrUtil.isBlank(reqVO.getData()) && commandBytes != PLUG_CARD_PASSTHROUGH_MAX_BYTES) {
            throw ServiceExceptionUtil.exception0(1_002_090_130,
                    "门锁透传开门指令必须是 10 字节：实际 " + commandBytes + " 字节，data=" + doorLockA4Command.commandHex);
        }

        Map<String, Object> timeSyncPayload = new LinkedHashMap<>();
        timeSyncPayload.put("data", timeSyncCommand.commandHex);
        BeancommRoomControlReqDTO timeSyncRequest = buildBeancommPassthroughRequest(ctx, timeSyncPayload);

        Map<String, Object> requestPayload = new LinkedHashMap<>();
        requestPayload.put("data", doorLockA4Command.commandHex);
        BeancommRoomControlReqDTO request = buildBeancommPassthroughRequest(ctx, requestPayload);

        Map<String, Object> responsePayload = new LinkedHashMap<>(requestPayload);
        responsePayload.put("command", command);
        responsePayload.put("commandName", commandName);
        responsePayload.put("timeSyncData", timeSyncCommand.commandHex);
        responsePayload.put("timeSyncProtocolMode", timeSyncCommand.protocolMode);
        responsePayload.put("timeSyncBytes", timeSyncBytes);
        responsePayload.put("timeSyncMessageId", timeSyncCommand.messageId);
        responsePayload.put("timeSyncUtc", timeSyncCommand.utcTime);
        responsePayload.put("timeSyncTime", formatA0UtcTime(timeSyncCommand.utcTime));
        responsePayload.put("timeSyncRequest", timeSyncRequest);
        responsePayload.put("protocolMode", doorLockA4Command.protocolMode);
        responsePayload.put("commandBytes", commandBytes);
        responsePayload.put("messageId", doorLockA4Command.messageId);
        responsePayload.put("functionMode", doorLockA4Command.functionMode);
        responsePayload.put("validUtc", doorLockA4Command.validUtcTime);
        responsePayload.put("validSeconds", doorLockA4Command.validSeconds);

        log.info("[BeancommOpenService][controlDoorLockPassthrough][A0对时下发前][storeId={}, roomId={}, bindId={}, orderId={}, command={}, commandName={}, hotelId={}, roomUuid={}, roomNo={}, type={}, passthroughMac={}, timeSyncMessageId={}, timeSyncUtc={}, bytes={}, data={}]",
                reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), reqVO.getOrderId(), command, commandName, ctx.store.getBeancommHotelId(),
                ctx.room.getBeancommRoomUuid(), getRoomNoForSend(ctx.room), ctx.bind.getBeancommDeviceType(), ctx.deviceMac,
                timeSyncCommand.messageId, timeSyncCommand.utcTime, timeSyncBytes, timeSyncCommand.commandHex);
        log.info("[BeancommOpenService][controlDoorLockPassthrough][A4开锁下发准备][storeId={}, roomId={}, bindId={}, orderId={}, command={}, commandName={}, hotelId={}, roomUuid={}, roomNo={}, type={}, passthroughMac={}, messageId={}, functionMode={}, validUtc={}, bytes={}, data={}]",
                reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), reqVO.getOrderId(), command, commandName, ctx.store.getBeancommHotelId(),
                ctx.room.getBeancommRoomUuid(), getRoomNoForSend(ctx.room), ctx.bind.getBeancommDeviceType(), ctx.deviceMac,
                doorLockA4Command.messageId, doorLockA4Command.functionMode, doorLockA4Command.validUtcTime, commandBytes, doorLockA4Command.commandHex);
        // 门锁模块直连透传同样不能把 A4 validUtc 当作门锁发生时间，原因同上。
        LocalDateTime commandTriggerTime = nowBeijingTime();

        BeancommOpenResponse<Object> timeSyncResp;
        try {
            timeSyncResp = beancommOpenClient.post("/room/control", timeSyncRequest, Object.class);
        } catch (RuntimeException ex) {
            saveBeancommTimeSyncCommandLog(ctx, timeSyncCommand, null, "门锁模块直连透传",
                    commandTriggerTime, reqVO.getPlatformSource(), reqVO.getUploadUser());
            throw ex;
        }
        responsePayload.put("timeSyncBeancommResponse", timeSyncResp);
        log.info("[BeancommOpenService][controlDoorLockPassthrough][A0对时下发成功][storeId={}, roomId={}, bindId={}, command={}, commandName={}, passthroughMac={}, messageId={}, data={}, response={}]",
                reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), command, commandName, ctx.deviceMac,
                timeSyncCommand.messageId, timeSyncCommand.commandHex, JsonUtils.toJsonString(timeSyncResp));
        saveBeancommTimeSyncCommandLog(ctx, timeSyncCommand, timeSyncResp, "门锁模块直连透传", commandTriggerTime,
                reqVO.getPlatformSource(), reqVO.getUploadUser());

        sleepBetweenA0AndA4(ctx, command, commandName, timeSyncCommand.commandHex, doorLockA4Command.commandHex, null);

        String rcuAckWaitKey = registerRcuA4AckWait(ctx, commandName, doorLockA4Command, reqVO.getPlatformSource(), reqVO.getUploadUser(), null);

        LocalDateTime a4AttemptTime = nowBeijingTime();
        BeancommOpenResponse<Object> openResp;
        try {
            openResp = beancommOpenClient.post("/room/control", request, Object.class);
        } catch (RuntimeException ex) {
            saveBeancommDownCommandLog(ctx, commandName, doorLockA4Command, null, "门锁模块直连透传",
                    a4AttemptTime, reqVO.getPlatformSource(), reqVO.getUploadUser());
            throw ex;
        }
        responsePayload.put("beancommResponse", openResp);
        log.info("[BeancommOpenService][controlDoorLockPassthrough][A4开锁下发成功][storeId={}, roomId={}, bindId={}, command={}, commandName={}, passthroughMac={}, messageId={}, data={}, response={}]",
                reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), command, commandName, ctx.deviceMac,
                doorLockA4Command.messageId, doorLockA4Command.commandHex, JsonUtils.toJsonString(openResp));
        saveBeancommDownCommandLog(ctx, commandName, doorLockA4Command, openResp, "门锁模块直连透传", a4AttemptTime,
                reqVO.getPlatformSource(), reqVO.getUploadUser());

        boolean cClientSubmissionOnly = LockLogPlatformConstants.PLATFORM_C_CLIENT_RCU.equalsIgnoreCase(
                StrUtil.trimToEmpty(reqVO.getPlatformSource()));
        BeancommRcuOpenAckService.AckResult rcuAck = cClientSubmissionOnly ? null
                : beancommRcuOpenAckService.awaitA4Ack(rcuAckWaitKey, getRcuAckWaitMillis(reqVO.getPlatformSource()));
        int retryCount = 0;
        BeancommOpenResponse<Object> retryResp = null;
        if (rcuAck == null && RCU_A4_MAX_RETRY_TIMES > 0) {
            retryCount = 1;
            log.warn("[BeancommOpenService][controlDoorLockPassthrough][首次A4后未匹配到B1执行记录，自动重发一次A4][storeId={}, roomId={}, bindId={}, command={}, commandName={}, passthroughMac={}, waitKey={}, messageId={}, data={}]",
                    reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), command, commandName, ctx.deviceMac, rcuAckWaitKey,
                    doorLockA4Command.messageId, doorLockA4Command.commandHex);
            retryResp = beancommOpenClient.post("/room/control", request, Object.class);
            saveBeancommDownCommandLog(ctx, commandName, doorLockA4Command, retryResp, "门锁模块直连透传", nowBeijingTime(),
                    reqVO.getPlatformSource(), reqVO.getUploadUser(), retryCount);
            responsePayload.put("retryBeancommResponse", retryResp);
            rcuAck = beancommRcuOpenAckService.awaitA4Ack(rcuAckWaitKey, RCU_A4_RETRY_ACK_WAIT_MILLIS);
        }

        BeancommRemoteControlRespVO respVO = buildBaseResp(ctx);
        respVO.setSuccess(rcuAck != null && rcuAck.isSuccess());
        respVO.setAction(ACTION_PASSTHROUGH);
        responsePayload.put("retryCount", retryCount);
        responsePayload.put("rcuAckWaitKey", rcuAckWaitKey);
        putRcuAckResult(responsePayload, rcuAck);
        if (cClientSubmissionOnly) {
            responsePayload.put("commandAccepted", true); // 已收到 A4 的 /room/control code=0
            responsePayload.put("commandSent", true);
            responsePayload.put("rcuAckPending", true); // B1/B4 异步记录，不参与 C 端页面完成条件
        }
        respVO.setPayload(responsePayload);
        applyRcuAckResult(respVO, "门锁透传", commandName, rcuAck, retryCount);

        refreshRoomPowerFromRcuOpenResponse(ctx, openResp, respVO, responsePayload);

        // C端发送前已经做过真实在线状态校验；发送后不再同步查询以免超出小程序等待时间。
        if (!cClientSubmissionOnly) {
            try {
                BeancommRemoteControlRespVO latest = getDeviceStatus(reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), reqVO.getOrderId());
                respVO.setStatus(latest.getStatus());
                copyLatestPower(respVO, latest);
                log.info("[BeancommOpenService][controlDoorLockPassthrough][状态回查成功][storeId={}, roomId={}, bindId={}, command={}, commandName={}, mac={}, messageId={}, power={}, status={}]",
                        reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), command, commandName, ctx.deviceMac,
                        doorLockA4Command.messageId, respVO.getPowerText(), JsonUtils.toJsonString(latest.getStatus()));
            } catch (Exception e) {
                log.info("[BeancommOpenService][controlDoorLockPassthrough][状态回查失败][storeId={}, roomId={}, bindId={}, command={}, commandName={}, mac={}, messageId={}, error={}]",
                        reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), command, commandName, ctx.deviceMac,
                        doorLockA4Command.messageId, e.getMessage(), e);
            }
        }
        fillPowerFromRoom(ctx, respVO);
        return respVO;
    }

    private DeviceControlContext buildAndCheckDeviceContext(Long storeId, Long roomId, Long bindId, Long orderId) {
        if (storeId == null) {
            throw ServiceExceptionUtil.exception0(1_002_090_101, "门店ID不能为空");
        }
        if (roomId == null) {
            throw ServiceExceptionUtil.exception0(1_002_090_102, "房间ID不能为空");
        }
        if (bindId == null) {
            throw ServiceExceptionUtil.exception0(1_002_090_111, "设备绑定ID不能为空");
        }

        StoreDO store = storeMapper.selectByIdAndDeletedFalse(storeId);
        if (store == null) {
            throw ServiceExceptionUtil.exception0(1_002_090_103, "门店不存在或已删除");
        }
        if (store.getBeancommHotelId() == null) {
            throw ServiceExceptionUtil.exception0(1_002_090_104, "当前门店未配置 RCU 网关酒店ID，请先完成 h_store.beancomm_hotel_id 映射");
        }

        RoomDO requestRoom = roomMapper.selectByIdAndStoreIdCard(roomId, storeId);
        if (requestRoom == null) {
            throw ServiceExceptionUtil.exception0(1_002_090_105, "房间不存在或不属于当前门店");
        }

        validateOrderIfPresent(storeId, orderId);

        RoomDeviceBindDO bind = roomDeviceBindMapper.selectOne(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getId, bindId)
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .eq(RoomDeviceBindDO::getDeleted, false)
                .last("LIMIT 1"));
        if (bind == null) {
            throw ServiceExceptionUtil.exception0(1_002_090_112, "RCU网关设备绑定不存在或已删除");
        }

        RoomDO room = roomMapper.selectByIdAndStoreIdCard(bind.getRoomId(), storeId);
        if (room == null) {
            throw ServiceExceptionUtil.exception0(1_002_090_113, "设备绑定的房间不存在或不属于当前门店");
        }
        if (StrUtil.isBlank(room.getBeancommRoomUuid()) && StrUtil.isBlank(room.getBeancommRoomNo()) && StrUtil.isBlank(room.getNickNum())) {
            throw ServiceExceptionUtil.exception0(1_002_090_106, "当前房间未配置 RCU 网关房间UUID或房号");
        }

        String rawMac = firstNotBlank(bind.getBeancommMac(), bind.getDeviceMac(), bind.getActiveDeviceMac());
        String beancommMac = normalizeBeancommMac(rawMac);
        if (StrUtil.isBlank(beancommMac)) {
            throw ServiceExceptionUtil.exception0(1_002_090_109, "当前设备未配置 RCU 网关设备MAC");
        }

        if (!Objects.equals(requestRoom.getId(), room.getId())) {
            log.warn("[BeancommOpenService][buildAndCheckDeviceContext][请求房间和设备绑定房间不同，按绑定房间控制][storeId={}, requestRoomId={}, bindRoomId={}, bindId={}]",
                    storeId, requestRoom.getId(), room.getId(), bind.getId());
        }

        log.info("[BeancommOpenService][buildAndCheckDeviceContext][通过][storeId={}, requestRoomId={}, actualRoomId={}, orderId={}, bindId={}, hotelId={}, roomUuid={}, roomNo={}, type={}, rawMac={}, beancommMac={}]",
                storeId, roomId, room.getId(), orderId, bind.getId(), store.getBeancommHotelId(), room.getBeancommRoomUuid(),
                getRoomNoForSend(room), bind.getBeancommDeviceType(), rawMac, beancommMac);

        DeviceControlContext ctx = new DeviceControlContext();
        ctx.store = store;
        ctx.room = room;
        ctx.orderId = orderId;
        ctx.bind = bind;
        ctx.deviceMac = beancommMac;
        return ctx;
    }

    private DeviceControlContext buildAndCheckPlugCardContext(Long storeId, Long roomId, Long orderId, Integer positionNo) {
        if (storeId == null || roomId == null) {
            throw ServiceExceptionUtil.exception0(1_002_090_102, "门店ID和房间ID不能为空");
        }
        StoreDO store = storeMapper.selectByIdAndDeletedFalse(storeId);
        if (store == null || store.getBeancommHotelId() == null) {
            throw ServiceExceptionUtil.exception0(1_002_090_104, "当前门店未绑定 RCU 网关酒店");
        }
        RoomDO room = roomMapper.selectByIdAndStoreIdCard(roomId, storeId);
        if (room == null) {
            throw ServiceExceptionUtil.exception0(1_002_090_105, "房间不存在或不属于当前门店");
        }
        validateOrderIfPresent(storeId, orderId);

        RoomDeviceBindDO bind = selectPowerSwitchBind(storeId, room.getId(), positionNo);
        if (bind == null) {
            RoomDO fallbackRoom = findRoomWithPowerSwitchBindByRoomNo(storeId, room, positionNo);
            if (fallbackRoom != null) {
                log.warn("[BeancommOpenService][buildAndCheckPlugCardContext][使用房号兜底取电开关][storeId={}, requestRoomId={}, fallbackRoomId={}]",
                        storeId, room.getId(), fallbackRoom.getId());
                room = fallbackRoom;
                bind = selectPowerSwitchBind(storeId, room.getId(), positionNo);
            }
        }
        if (bind == null) {
            throw ServiceExceptionUtil.exception0(1_002_090_108, "当前房间未绑定取电开关设备");
        }

        DeviceControlContext ctx = new DeviceControlContext();
        ctx.store = store;
        ctx.room = room;
        ctx.orderId = orderId;
        ctx.bind = bind;
        ctx.deviceMac = normalizeBeancommMac(firstNotBlank(bind.getBeancommMac(), bind.getDeviceMac(), bind.getActiveDeviceMac()));
        if (StrUtil.isBlank(ctx.deviceMac)) {
            throw ServiceExceptionUtil.exception0(1_002_090_109, "当前取电开关未配置 RCU 网关设备MAC");
        }
        return ctx;
    }

    private void validateOrderIfPresent(Long storeId, Long orderId) {
        if (orderId == null) {
            return;
        }
        LiveOrderDO order = liveOrderMapper.selectOne(new LambdaQueryWrapper<LiveOrderDO>()
                .eq(LiveOrderDO::getId, orderId)
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getDeleted, false)
                .last("LIMIT 1"));
        if (order == null) {
            throw ServiceExceptionUtil.exception0(1_002_090_107, "入住单不存在，或订单不属于当前门店");
        }
    }

    private RoomDeviceBindDO selectPowerSwitchBind(Long storeId, Long roomId, Integer positionNo) {
        LambdaQueryWrapper<RoomDeviceBindDO> wrapper = new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .eq(RoomDeviceBindDO::getRoomId, roomId)
                // 兼容历史错误数据：旧版本曾把 plug_card 写成 GATEWAY；升级后未重新同步前仍允许按原始 type 找到设备。
                .and(w -> w.eq(RoomDeviceBindDO::getBindRole, BIND_ROLE_POWER_SWITCH)
                        .or().eq(RoomDeviceBindDO::getBeancommDeviceType, BEANCOMM_TYPE_PLUG_CARD))
                .eq(RoomDeviceBindDO::getDeleted, false)
                .orderByAsc(RoomDeviceBindDO::getPositionNo)
                .last("LIMIT 1");
        if (positionNo != null) {
            wrapper.eq(RoomDeviceBindDO::getPositionNo, positionNo);
        }
        return roomDeviceBindMapper.selectOne(wrapper);
    }

    private RoomDO findRoomWithPowerSwitchBindByRoomNo(Long storeId, RoomDO requestRoom, Integer positionNo) {
        String roomKey = normalizeRoomNo(getRoomNoForMatch(requestRoom));
        if (StrUtil.isBlank(roomKey)) {
            return null;
        }
        List<RoomDO> rooms = roomMapper.selectList(new LambdaQueryWrapper<RoomDO>()
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)
                .orderByAsc(RoomDO::getId));
        for (RoomDO candidate : rooms) {
            if (candidate == null || Objects.equals(candidate.getId(), requestRoom.getId())) {
                continue;
            }
            if (!Objects.equals(roomKey, normalizeRoomNo(getRoomNoForMatch(candidate)))) {
                continue;
            }
            RoomDeviceBindDO bind = selectPowerSwitchBind(storeId, candidate.getId(), positionNo);
            if (bind != null && StrUtil.isNotBlank(firstNotBlank(bind.getBeancommMac(), bind.getDeviceMac(), bind.getActiveDeviceMac()))) {
                return candidate;
            }
        }
        return null;
    }

    private BeancommRoomStatusDTO findTargetStatus(List<BeancommRoomStatusDTO> statusList, DeviceControlContext ctx) {
        if (CollUtil.isEmpty(statusList)) {
            return null;
        }
        for (BeancommRoomStatusDTO statusDTO : statusList) {
            if (statusDTO == null) {
                continue;
            }
            boolean macMatch = StrUtil.equalsIgnoreCase(normalizeBeancommMac(ctx.deviceMac), normalizeBeancommMac(statusDTO.getMac()));
            boolean typeMatch = StrUtil.isBlank(ctx.bind.getBeancommDeviceType())
                    || StrUtil.equalsIgnoreCase(ctx.bind.getBeancommDeviceType(), statusDTO.getType());
            if (macMatch && typeMatch) {
                return statusDTO;
            }
        }
        return null;
    }

    private void validateDeviceAction(DeviceControlContext ctx, String action) {
        if (StrUtil.isBlank(action)) {
            throw ServiceExceptionUtil.exception0(1_002_090_114, "RCU网关控制动作不能为空");
        }
        if (!SUPPORTED_ACTIONS.contains(action)) {
            throw ServiceExceptionUtil.exception0(1_002_090_115, "当前动作暂未开放或文档未明确支持：" + action);
        }
        String type = StrUtil.blankToDefault(ctx.bind.getBeancommDeviceType(), "").toLowerCase();
        if (READ_ONLY_TYPES.contains(type)) {
            throw ServiceExceptionUtil.exception0(1_002_090_116, "该设备类型只支持状态展示，暂不支持控制：" + type);
        }
    }

    private String normalizeAction(String action) {
        return action == null ? null : action.trim();
    }

    private Map<String, Object> normalizePayload(String action, Map<String, Object> payload) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (payload != null) {
            result.putAll(payload);
        }
        // 去掉空值，避免对方接口把空字符串当成非法参数。
        result.entrySet().removeIf(e -> e.getValue() == null || (e.getValue() instanceof String && StrUtil.isBlank((String) e.getValue())));
        if (ACTION_PASSTHROUGH.equals(action)) {
            Object data = result.get("data");
            String normalizedData = normalizePassthroughHex(data == null ? null : String.valueOf(data), "透传 payload.data");
            result.clear();
            result.put("data", normalizedData);
        }
        return result;
    }


    private void validatePlugCardPassthroughTarget(DeviceControlContext ctx) {
        String type = StrUtil.blankToDefault(ctx.bind.getBeancommDeviceType(), "").trim().toLowerCase(Locale.ROOT);
        String role = StrUtil.blankToDefault(ctx.bind.getBindRole(), "").trim().toUpperCase(Locale.ROOT);
        boolean typeOk = BEANCOMM_TYPE_PLUG_CARD.equals(type) || BEANCOMM_TYPE_DRY_CONTACT.equals(type);
        boolean roleOk = BIND_ROLE_DRY_CONTACT.equals(role) || BIND_ROLE_POWER_SWITCH.equals(role);
        if (!typeOk && !roleOk) {
            throw ServiceExceptionUtil.exception0(1_002_090_128, "现阶段透传只支持插卡取电/干接点设备");
        }

        // 产品名称用于区分两类外观相同但业务能力不同的插卡取电设备：
        // 1. “插卡取电”：只负责房间通断电，严禁下发普通开门/应急开门；
        // 2. “门锁-插卡取电”：作为门锁干接点透传通道，允许下发普通开门/应急开门。
        // 前端会隐藏按钮，这里仍必须做服务端校验，防止绕过页面直接调用接口。
        String identityText = buildPlugCardDoorLockIdentityText(ctx.bind);
        if (!identityText.contains("门锁")) {
            throw ServiceExceptionUtil.exception0(1_002_090_131,
                    "当前插卡取电设备名称不包含“门锁”，不允许普通开门或应急开门：" + identityText);
        }
    }

    /**
     * 门锁-插卡取电的“门锁”标识可能存在于本地 product_name，也可能存在于翼数原始回包 device_name/nick_name。
     * 后端校验要和前端展示保持一致，避免页面判断为门锁透传设备，但接口只看 product_name 导致误拦截。
     */
    private String buildPlugCardDoorLockIdentityText(RoomDeviceBindDO bind) {
        if (bind == null) {
            return "";
        }
        List<String> parts = new ArrayList<>();
        parts.add(StrUtil.trimToEmpty(bind.getProductName()));
        parts.add(StrUtil.trimToEmpty(bind.getBeancommDeviceName()));
        parts.add(extractBeancommDeviceNameText(bind.getBeancommRawJson()));
        parts.add(extractBeancommDeviceNameText(bind.getBeancommLastStatus()));
        return String.join(" ", parts).trim();
    }

    private String extractBeancommDeviceNameText(String jsonText) {
        if (StrUtil.isBlank(jsonText)) {
            return "";
        }
        try {
            Map<String, Object> map = JsonUtils.parseObject(jsonText, new TypeReference<Map<String, Object>>() {});
            if (map == null || map.isEmpty()) {
                return "";
            }
            return String.join(" ", Arrays.asList(
                    Objects.toString(map.get("device_name"), ""),
                    Objects.toString(map.get("deviceName"), ""),
                    Objects.toString(map.get("nick_name"), ""),
                    Objects.toString(map.get("nickName"), ""),
                    Objects.toString(map.get("name"), "")
            )).trim();
        } catch (Exception ignored) {
            return "";
        }
    }

    private String normalizePlugCardPassthroughCommand(String command) {
        String normalized = command == null ? null : command.trim().toLowerCase(Locale.ROOT);
        if (StrUtil.isBlank(normalized)) {
            // 兼容上一版“透传开门”按钮，未传 command 时默认按普通开门处理。
            return COMMAND_NORMAL_OPEN;
        }
        normalized = normalized.replace("-", "_");
        if (COMMAND_OPEN.equals(normalized)
                || COMMAND_NORMAL_OPEN.equals(normalized)
                || "normal_open".equals(normalized)
                || "ordinary".equals(normalized)
                || "ordinary_open".equals(normalized)
                || "common".equals(normalized)
                || "common_open".equals(normalized)
                || "0d".equals(normalized)
                || "普通".equals(normalized)
                || "普通开门".equals(normalized)) {
            return COMMAND_NORMAL_OPEN;
        }
        if (COMMAND_EMERGENCY_OPEN.equals(normalized)
                || "emergency_open".equals(normalized)
                || "urgent".equals(normalized)
                || "urgent_open".equals(normalized)
                || "0e".equals(normalized)
                || "应急".equals(normalized)
                || "应急开门".equals(normalized)) {
            return COMMAND_EMERGENCY_OPEN;
        }
        if (COMMAND_CLOSE.equals(normalized) || "close_lock".equals(normalized) || "关门".equals(normalized) || "透传关门".equals(normalized)) {
            throw ServiceExceptionUtil.exception0(1_002_090_129, "透传关门已隐藏且不再下发；当前只支持普通开门/应急开门");
        }
        throw ServiceExceptionUtil.exception0(1_002_090_129, "透传动作只支持普通开门/应急开门");
    }

    private String getPlugCardOpenCommandName(String command) {
        return COMMAND_EMERGENCY_OPEN.equals(command) ? "应急开门" : "普通开门";
    }

    private String getPlugCardOpenFunctionMode(String command) {
        return COMMAND_EMERGENCY_OPEN.equals(command) ? A4_EMERGENCY_OPEN_FUNCTION_MODE : A4_NORMAL_OPEN_FUNCTION_MODE;
    }

    /**
     * 干接点透传开门：默认生成图片协议中的 10 字节 A4 帧。
     *
     * 10B 格式：
     * A4(1B) + 指令序号(3B) + 有效期UTC时间(4B) + 功能模式(1B) + 校验位(1B)
     *
     * 功能模式：
     * 0D = 开锁-干接点普通权限
     * 0E = 开锁-干接点应急权限
     */
    private DoorLockA4Command resolvePlugCardPassthroughData(DeviceControlContext ctx, String command) {
        DoorLockA4Command result = new DoorLockA4Command();
        String messageId = null;
        String functionMode = getPlugCardOpenFunctionMode(command);
        String validUtcTime = null;
        try {
            messageId = nextDoorLockMessageId(ctx.store.getId(), ctx.room.getId(), ctx.room);
            int validSeconds = A4_DEFAULT_VALID_SECONDS;
            validUtcTime = LockUtil2.getFutureUTCTime(validSeconds);

            result.commandHex = buildPlugCardA4Open10Command(messageId, validUtcTime, functionMode);
            // 日志“设备”列展示真实门锁 MAC；RCU / 干接点 MAC 只作为透传通道。
            result.lockMac = resolveRoomDoorLockMacForLog(ctx);
            result.messageId = messageId;
            result.functionMode = functionMode;
            result.validUtcTime = validUtcTime;
            result.validSeconds = validSeconds;
            result.protocolMode = PLUG_CARD_PASSTHROUGH_PROTOCOL_A4_OPEN_10;

            int bytes = countHexBytes(result.commandHex);
            if (bytes != PLUG_CARD_PASSTHROUGH_MAX_BYTES) {
                throw exception(HOTEL_BEANCOMM_OPEN_188, bytes, result.commandHex);
            }
            return result;
        } catch (Exception e) {
            log.error("[BeancommOpenService][resolvePlugCardPassthroughData][10字节A4开门指令生成失败][storeId={}, roomId={}, bindId={}, command={}, commandName={}, plugCardMac={}, messageId={}, functionMode={}, validUtc={}]",
                    ctx.store.getId(), ctx.room.getId(), ctx.bind.getId(), command, getPlugCardOpenCommandName(command), ctx.deviceMac, messageId, functionMode, validUtcTime, e);
            throw ServiceExceptionUtil.exception0(1_002_090_123,
                    getBeancommDeviceTypeName(ctx) + "透传" + getPlugCardOpenCommandName(command) + "10B指令生成失败：" + e.getMessage());
        }
    }

    /**
     * 原干接点透传完整 A4 逻辑：20 字节 / 40 HEX。
     * 按用户要求保留，不删除；当前不再作为默认 payload.data 下发，新逻辑改为图片协议中的 10B A4 干接点开门帧。
     */
    private DoorLockA4Command resolvePlugCardPassthroughDataLegacyFullA4(DeviceControlContext ctx, String command) {
        DoorLockA4Command result = new DoorLockA4Command();
        String storeCode = null;
        String lockMac = null;
        String messageId = null;
        String baseId = null;
        String functionMode = COMMAND_CLOSE.equals(command) ? A4_CLOSE_FUNCTION_MODE : A4_OPEN_FUNCTION_MODE;
        String validUtcTime = null;
        try {
            storeCode = LockUtil2.normalizeStoreIdHex(ctx.store.getCode());
            lockMac = resolveRoomDoorLockMacForPassthrough(ctx);
            messageId = nextDoorLockMessageId(ctx.store.getId(), ctx.room.getId(), ctx.room);
            baseId = resolveA4BaseId(ctx.store, null);
            int validSeconds = A4_DEFAULT_VALID_SECONDS;
            validUtcTime = LockUtil2.getFutureUTCTime(validSeconds);

            result.commandHex = buildPlugCardLegacyFullA4Command(storeCode, lockMac, messageId, validUtcTime, baseId, functionMode);
            result.lockMac = lockMac;
            result.messageId = messageId;
            result.baseId = baseId;
            result.functionMode = functionMode;
            result.validUtcTime = validUtcTime;
            result.validSeconds = validSeconds;
            result.protocolMode = PLUG_CARD_PASSTHROUGH_PROTOCOL_A4_FULL_LEGACY;
            return result;
        } catch (Exception e) {
            log.error("[BeancommOpenService][resolvePlugCardPassthroughDataLegacyFullA4][完整A4指令生成失败][storeId={}, roomId={}, bindId={}, command={}, storeCode={}, plugCardMac={}, lockMac={}, messageId={}, baseId={}, functionMode={}, validUtc={}]",
                    ctx.store.getId(), ctx.room.getId(), ctx.bind.getId(), command, storeCode, ctx.deviceMac, lockMac, messageId, baseId, functionMode, validUtcTime, e);
            throw ServiceExceptionUtil.exception0(1_002_090_123,
                    (COMMAND_CLOSE.equals(command) ? "干接点透传完整A4关门指令生成失败：" : "干接点透传完整A4开门指令生成失败：") + e.getMessage());
        }
    }

    private String buildPlugCardLegacyFullA4Command(String storeCode,
                                                   String lockMac,
                                                   String messageId,
                                                   String validUtcTime,
                                                   String baseId,
                                                   String functionMode) throws Exception {
        String buildNum = LockUtil2.leftPadHex(A4_DEFAULT_BUILD_NUM, 1, "A4楼栋标识");
        String floorNum = LockUtil2.leftPadHex(A4_DEFAULT_FLOOR_NUM, 2, "A4楼层标识");
        return LockUtil2.cmdA4(storeCode, lockMac, messageId, validUtcTime, buildNum, floorNum, baseId, functionMode).toLowerCase(Locale.ROOT);
    }

    private String buildPlugCardA4Open10Command(String messageId,
                                                String validUtcTime,
                                                String functionMode) throws Exception {
        String commandHex = LockUtil2.cmdA4DryContactOpen10(messageId, validUtcTime, functionMode).toLowerCase(Locale.ROOT);
        int bytes = countHexBytes(commandHex);
        if (bytes != PLUG_CARD_PASSTHROUGH_MAX_BYTES) {
            throw exception(HOTEL_BEANCOMM_OPEN_188, bytes, commandHex);
        }
        return commandHex;
    }

    private DoorLockA0Command resolveA0TimeSyncData(DeviceControlContext ctx, String requestLockMac) {
        DoorLockA0Command result = new DoorLockA0Command();
        String messageId = null;
        String utcTime = null;
        try {
            messageId = nextDoorLockMessageId(ctx.store.getId(), ctx.room.getId(), ctx.room);
            utcTime = LockUtil2.getCurrentUTCTimeHex();
            result.commandHex = LockUtil2.cmdA0GatewayTimeSync9(messageId, utcTime).toLowerCase(Locale.ROOT);
            result.lockMac = resolveDoorLockMacForLog(ctx, requestLockMac);
            result.messageId = messageId;
            result.utcTime = utcTime;
            result.protocolMode = PLUG_CARD_PASSTHROUGH_PROTOCOL_A0_TIME_SYNC_9;

            int bytes = countHexBytes(result.commandHex);
            if (bytes != GATEWAY_TIME_SYNC_MAX_BYTES) {
                throw exception(HOTEL_BEANCOMM_OPEN_189, bytes, result.commandHex);
            }
            return result;
        } catch (Exception e) {
            log.error("[BeancommOpenService][resolveA0TimeSyncData][9字节A0对时指令生成失败][storeId={}, roomId={}, bindId={}, plugCardMac={}, requestLockMac={}, messageId={}, utcTime={}]",
                    ctx.store == null ? null : ctx.store.getId(),
                    ctx.room == null ? null : ctx.room.getId(),
                    ctx.bind == null ? null : ctx.bind.getId(),
                    ctx.deviceMac, requestLockMac, messageId, utcTime, e);
            throw ServiceExceptionUtil.exception0(1_002_090_132, "翼数网关A0对时指令生成失败：" + e.getMessage());
        }
    }

    private BeancommRoomControlReqDTO buildBeancommPassthroughRequest(DeviceControlContext ctx, Map<String, Object> payload) {
        BeancommRoomControlReqDTO request = new BeancommRoomControlReqDTO();
        fillRoomLocate(request, ctx);
        request.setAction(ACTION_PASSTHROUGH);
        // 透传目标是当前房间已有的 RCU/干接点/门锁模块设备，mac 必须使用翼数平台识别的设备 MAC。
        request.setMac(ctx.deviceMac);
        request.setPayload(payload);
        return request;
    }


    private String registerRcuA4AckWait(DeviceControlContext ctx,
                                        String commandName,
                                        DoorLockA4Command a4Command,
                                        String requestPlatformSource,
                                        String uploadUser,
                                        String traceId) {
        if (ctx == null || a4Command == null) {
            return null;
        }
        String resolvedPlatformSource = resolveRcuDownPlatformSource(requestPlatformSource);
        String resolvedUploadUser = resolveRcuDownUploadUser(resolvedPlatformSource, uploadUser);
        return beancommRcuOpenAckService.registerA4Send(
                ctx.store == null ? null : ctx.store.getId(),
                ctx.room == null ? null : ctx.room.getId(),
                ctx.room == null ? null : getRoomNoForSend(ctx.room),
                firstNotBlank(cleanMacForLog(a4Command.lockMac), resolveRoomDoorLockMacForLog(ctx), cleanMacForLog(ctx.deviceMac)),
                cleanMacForLog(ctx.deviceMac),
                a4Command.messageId,
                commandName,
                a4Command.functionMode,
                a4Command.commandHex,
                resolvedPlatformSource,
                resolvedUploadUser,
                traceId
        );
    }

    private void putRcuAckResult(Map<String, Object> responsePayload,
                                 BeancommRcuOpenAckService.AckResult ackResult) {
        if (responsePayload == null) {
            return;
        }
        responsePayload.put("rcuAckReceived", ackResult != null);
        if (ackResult == null) {
            responsePayload.put("rcuAckSuccess", false);
            responsePayload.put("rcuAckMessage", "未匹配到门锁B1真实执行记录");
            return;
        }
        responsePayload.put("rcuAckSuccess", ackResult.isSuccess());
        responsePayload.put("rcuAckA4MessageId", ackResult.getA4MessageId());
        responsePayload.put("rcuAckB1MessageId", ackResult.getB1MessageId());
        responsePayload.put("rcuAckPhysicalCode", ackResult.getPhysicalCode());
        responsePayload.put("rcuAckOperationCode", ackResult.getOperationCode());
        responsePayload.put("rcuAckResultCode", ackResult.getExecuteResultCode());
        responsePayload.put("rcuAckResultName", ackResult.getExecuteResultName());
        responsePayload.put("rcuAckPlatformSource", ackResult.getPlatformSource());
        responsePayload.put("rcuAckUploadUser", ackResult.getUploadUser());
        responsePayload.put("rcuAckEventTime", ackResult.getEventTime());
        responsePayload.put("rcuAckRawHex", ackResult.getRawHex());
    }

    private void applyRcuAckResult(BeancommRemoteControlRespVO respVO,
                                   String targetName,
                                   String commandName,
                                   BeancommRcuOpenAckService.AckResult ackResult,
                                   int retryCount) {
        if (respVO == null) {
            return;
        }
        if (ackResult != null && ackResult.isSuccess()) {
            respVO.setSuccess(true);
            respVO.setMessage(targetName + "已先下发A0对时，再下发" + commandName
                    + "10B指令" + (retryCount > 0 ? "，首次未匹配到B1后已自动重发一次A4" : "")
                    + "；已匹配到门锁B1真实执行记录，门锁已动作");
            return;
        }
        // 这里不能返回 false 再驱动上层尝试其它候选通道，也不能自动重发 A4。
        // A4 是真实开门动作；B1/B5 只是异步物理日志回调，生产环境可能延迟到达。
        // 返回 success=true 表示“翼数云已接收 A0/A4 下发请求”，是否匹配真实动作以 payload.rcuAckReceived 为准。
        // 注意：不要把“未匹配到 B1”的技术排查说明直接放到 message 返回给前端，否则 PC 后台会弹出很长的提示框。
        // 该详细说明只写入后端日志，前端只需要知道指令已下发。
        respVO.setSuccess(true);
        respVO.setMessage(targetName + "已下发" + commandName + "指令");
        log.info("[BeancommOpenService][applyRcuAckResult][未在等待窗口内匹配到门锁B1真实执行记录，已静默返回前端][targetName={}, commandName={}, retryCount={}, responseMessage={}]",
                targetName,
                commandName,
                retryCount,
                "为避免重复开门，本次不自动重发A4，也不继续尝试其它候选通道；真实动作记录以后续RCU回调/门锁日志为准");
    }

    private void sleepBetweenA0AndA4(DeviceControlContext ctx,
                                      String command,
                                      String commandName,
                                      String a0Hex,
                                      String a4Hex,
                                      String traceId) {
        if (A0_TO_A4_INTERVAL_MILLIS <= 0) {
            return;
        }
        try {
            Thread.sleep(A0_TO_A4_INTERVAL_MILLIS);
            log.info("[BeancommOpenService][sleepBetweenA0AndA4][A0对时后等待完成，准备下发A4][storeId={}, roomId={}, bindId={}, command={}, commandName={}, mac={}, traceId={}, delayMs={}, a0={}, a4={}]",
                    ctx == null || ctx.store == null ? null : ctx.store.getId(),
                    ctx == null || ctx.room == null ? null : ctx.room.getId(),
                    ctx == null || ctx.bind == null ? null : ctx.bind.getId(),
                    command, commandName,
                    ctx == null ? null : ctx.deviceMac,
                    traceId, A0_TO_A4_INTERVAL_MILLIS, a0Hex, a4Hex);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw ServiceExceptionUtil.exception0(1_002_090_133, "A0对时后等待A4下发被中断");
        }
    }

    private int countHexBytes(String hex) {
        if (hex == null) {
            return 0;
        }
        return LockUtil2.cleanHex(hex).length() / 2;
    }

    private String resolveRoomDoorLockMacForPassthrough(DeviceControlContext ctx) {
        String lockMac = resolveDoorLockMacForLog(ctx, null);
        if (StrUtil.isBlank(lockMac)) {
            throw ServiceExceptionUtil.exception0(1_002_090_124,
                    "当前房间未绑定真实门锁，无法自动生成A4开锁透传指令；请先在房间设备绑定里配置主门锁MAC");
        }
        return normalizeDoorLockMacOrThrow(lockMac, "房间主门锁MAC");
    }

    private String normalizeDoorLockMacOrThrow(String rawMac, String fieldName) {
        try {
            return LockUtil2.normalizeDeviceMacHex(rawMac);
        } catch (Exception e) {
            throw ServiceExceptionUtil.exception0(1_002_090_124, fieldName + "为空或格式错误，无法动态生成A4指令：" + rawMac);
        }
    }

    private DoorLockA4Command resolveDoorLockPassthroughData(DeviceControlContext ctx,
                                                               BeancommDoorLockPassthroughReqVO reqVO,
                                                               String command) {
        DoorLockA4Command result = new DoorLockA4Command();
        String commandName = getPlugCardOpenCommandName(command);
        String fieldName = "门锁透传" + commandName + "HEX";

        // 兼容调试场景：如果请求显式传了 data，就直接使用请求 data；正常业务每次动态生成 10B A4 开门指令。
        if (StrUtil.isNotBlank(reqVO.getData())) {
            result.commandHex = normalizePassthroughHex(reqVO.getData(), fieldName, -1);
            result.lockMac = resolveDoorLockMacForLog(ctx, reqVO.getLockMac());
            result.messageId = "MANUAL";
            result.functionMode = firstNotBlank(reqVO.getFunctionMode(), getPlugCardOpenFunctionMode(command));
            result.validUtcTime = "MANUAL";
            result.validSeconds = reqVO.getValidSeconds() == null ? A4_DEFAULT_VALID_SECONDS : reqVO.getValidSeconds();
            result.protocolMode = "MANUAL_HEX";
            return result;
        }

        String messageId = null;
        String functionMode = null;
        String validUtcTime = null;
        try {
            messageId = nextDoorLockMessageId(ctx.store.getId(), ctx.room.getId(), ctx.room);
            functionMode = LockUtil2.leftPadHex(firstNotBlank(reqVO.getFunctionMode(), getPlugCardOpenFunctionMode(command)), 1, "A4干接点开门功能模式");
            int validSeconds = reqVO.getValidSeconds() == null ? A4_DEFAULT_VALID_SECONDS : Math.max(0, reqVO.getValidSeconds());
            validUtcTime = LockUtil2.getFutureUTCTime(validSeconds);

            result.commandHex = buildPlugCardA4Open10Command(messageId, validUtcTime, functionMode);
            result.lockMac = resolveDoorLockMacForLog(ctx, reqVO.getLockMac());
            result.messageId = messageId;
            result.functionMode = functionMode;
            result.validUtcTime = validUtcTime;
            result.validSeconds = validSeconds;
            result.protocolMode = PLUG_CARD_PASSTHROUGH_PROTOCOL_A4_OPEN_10;
            return result;
        } catch (Exception e) {
            log.error("[BeancommOpenService][resolveDoorLockPassthroughData][10B A4开门指令生成失败][storeId={}, roomId={}, command={}, commandName={}, messageId={}, functionMode={}, validUtc={}]",
                    ctx.store.getId(), ctx.room.getId(), command, commandName, messageId, functionMode, validUtcTime, e);
            throw ServiceExceptionUtil.exception0(1_002_090_123, "门锁透传" + commandName + "10B指令生成失败：" + e.getMessage());
        }
    }

    private Map<String, Object> buildPassthroughChangeMessage(DeviceControlContext ctx, Map<String, Object> payload) {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("room_uuid", ctx.room.getBeancommRoomUuid());
        message.put("device_name", firstNotBlank(ctx.bind.getBeancommDeviceName(), ctx.bind.getProductName(), getBeancommDeviceTypeName(ctx)));
        message.put("nick_name", firstNotBlank(ctx.bind.getBeancommDeviceName(), ctx.bind.getProductName(), getBeancommDeviceTypeName(ctx)));
        message.put("type", ctx.bind.getBeancommDeviceType());
        message.put("mac", ctx.deviceMac);

        Map<String, Object> change = new LinkedHashMap<>();
        change.put(ACTION_PASSTHROUGH, payload == null ? null : payload.get("data"));
        message.put("change", change);
        return message;
    }

    private String buildPassthroughTraceId(DeviceControlContext ctx, String data) {
        long now = System.currentTimeMillis();
        String roomId = ctx == null || ctx.room == null || ctx.room.getId() == null ? "0" : String.valueOf(ctx.room.getId());
        String bindId = ctx == null || ctx.bind == null || ctx.bind.getId() == null ? "0" : String.valueOf(ctx.bind.getId());
        String tail = StrUtil.blankToDefault(data, "0000");
        if (tail.length() > 8) {
            tail = tail.substring(tail.length() - 8);
        }
        return "BCPT" + now + "R" + roomId + "B" + bindId + tail.toUpperCase(Locale.ROOT);
    }

    private String getBeancommDeviceTypeName(DeviceControlContext ctx) {
        if (ctx == null || ctx.bind == null) {
            return "设备";
        }
        String type = StrUtil.blankToDefault(ctx.bind.getBeancommDeviceType(), "").trim().toLowerCase(Locale.ROOT);
        Map<String, String> typeNameMap = new HashMap<>();
        typeNameMap.put("plug_card", "插卡取电");
        typeNameMap.put("dry_contact", "干接点");
        typeNameMap.put("zero_fire_switch", "零火开关");
        typeNameMap.put("single_fire_switch", "单火开关");
        typeNameMap.put("smart_light", "智能灯");
        typeNameMap.put("smart_light_c", "集控亮度灯");
        typeNameMap.put("curtain", "窗帘");
        typeNameMap.put("temp_controller", "温控器");
        typeNameMap.put("infrared_ac", "空调");
        typeNameMap.put("gateway", "网关");
        typeNameMap.put("door_sensor", "门磁");
        return StrUtil.blankToDefault(typeNameMap.get(type), StrUtil.blankToDefault(ctx.bind.getBeancommDeviceName(), "设备"));
    }

    private String normalizePassthroughHex(String hex, String fieldName) {
        return normalizePassthroughHex(hex, fieldName, PASSTHROUGH_MAX_HEX_LENGTH);
    }

    private String normalizePassthroughHex(String hex, String fieldName, int maxHexLength) {
        String text = hex == null ? null : hex.trim()
                .replace(" ", "")
                .replace(":", "")
                .replace("-", "")
                .replace("0x", "")
                .replace("0X", "");
        if (StrUtil.isBlank(text)) {
            throw ServiceExceptionUtil.exception0(1_002_090_119, fieldName + "不能为空");
        }
        if ((text.length() & 1) == 1) {
            throw ServiceExceptionUtil.exception0(1_002_090_120, fieldName + "必须是偶数位 HEX");
        }
        if (maxHexLength > 0 && text.length() > maxHexLength) {
            throw ServiceExceptionUtil.exception0(1_002_090_121, fieldName + "最大 12 字节，即最多 24 个 HEX 字符");
        }
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            boolean hexChar = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
            if (!hexChar) {
                throw ServiceExceptionUtil.exception0(1_002_090_122, fieldName + "只能包含 0-9、a-f、A-F");
            }
        }
        return text.toLowerCase(Locale.ROOT);
    }

    private String resolveDoorLockMac(DeviceControlContext ctx, String requestLockMac) {
        String raw = firstNotBlank(requestLockMac);
        if (StrUtil.isBlank(raw) && isDoorLockLikeBind(ctx.bind)) {
            raw = firstNotBlank(ctx.bind.getDeviceMac(), ctx.bind.getActiveDeviceMac(), ctx.bind.getBeancommMac());
        }
        if (StrUtil.isBlank(raw)) {
            RoomDeviceBindDO masterLockBind = roomDeviceBindMapper.selectOne(new LambdaQueryWrapper<RoomDeviceBindDO>()
                    .eq(RoomDeviceBindDO::getStoreId, ctx.store.getId())
                    .eq(RoomDeviceBindDO::getRoomId, ctx.room.getId())
                    .eq(RoomDeviceBindDO::getDeleted, false)
                    .in(RoomDeviceBindDO::getBindRole, BIND_ROLE_MASTER_LOCK, BIND_ROLE_DOOR_LOCK_MODULE)
                    .orderByDesc(RoomDeviceBindDO::getPrimaryFlag)
                    .orderByAsc(RoomDeviceBindDO::getPositionNo)
                    .last("LIMIT 1"));
            if (masterLockBind != null) {
                raw = firstNotBlank(masterLockBind.getDeviceMac(), masterLockBind.getActiveDeviceMac(), masterLockBind.getBeancommMac());
            }
        }
        if (StrUtil.isBlank(raw)) {
            raw = firstNotBlank(ctx.bind.getDeviceMac(), ctx.bind.getActiveDeviceMac(), ctx.bind.getBeancommMac());
        }
        try {
            return LockUtil2.normalizeDeviceMacHex(raw);
        } catch (Exception e) {
            throw ServiceExceptionUtil.exception0(1_002_090_124, "真实门锁MAC为空或格式错误，无法动态生成A4指令：" + raw);
        }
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
        String name = (firstNotBlank(bind.getProductName(), bind.getBeancommDeviceName(), "") + "").toLowerCase(Locale.ROOT);
        return name.contains("门锁") || name.contains("锁") || name.contains("lock");
    }

    /**
     * 门锁日志展示使用的真实门锁 MAC。
     *
     * <p>注意：RCU 透传时 /room/control 的 request.mac 必须仍然是干接点/门锁模块等 RCU 设备 MAC，
     * 但门锁日志里的“设备”列应该展示房间主门锁 MAC，不能展示网关或取电开关 MAC。</p>
     */
    private String resolveRoomDoorLockMacForLog(DeviceControlContext ctx) {
        return resolveDoorLockMacForLog(ctx, null);
    }

    private String resolveDoorLockMacForLog(DeviceControlContext ctx, String requestLockMac) {
        String requestMac = cleanMacForLog(requestLockMac);
        if (StrUtil.isNotBlank(requestMac)) {
            return requestMac;
        }
        if (ctx == null || ctx.store == null || ctx.room == null) {
            return null;
        }

        // 关键修复：RCU 透传控制时 ctx.bind 是“下发通道”（plug_card / dry_contact / gateway），
        // 即使产品名叫“门锁-插卡取电”，也不能把该通道 MAC 当成门锁 MAC 写入门锁日志。
        // 因此这里必须优先查房间真实主门锁/门锁模块，最后才允许使用当前绑定。
        RoomDeviceBindDO doorLockBind = selectBestDoorLockBindForLog(ctx.store.getId(), ctx.room.getId());
        String bindMac = cleanMacForLog(macFromBind(doorLockBind));
        if (StrUtil.isNotBlank(bindMac)) {
            return bindMac;
        }

        if (isDoorLockLikeBind(ctx.bind)) {
            return cleanMacForLog(macFromBind(ctx.bind));
        }
        return null;
    }

    private RoomDeviceBindDO selectBestDoorLockBindForLog(Long storeId, Long roomId) {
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
        if (isUsableDoorLockBindForLog(masterLockBind)) {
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
        if (isUsableDoorLockBindForLog(physicalLockBind)) {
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
        if (isUsableDoorLockBindForLog(moduleBind)) {
            return moduleBind;
        }
        return null;
    }

    private boolean isUsableDoorLockBindForLog(RoomDeviceBindDO bind) {
        return bind != null && !isRcuTransportBind(bind) && StrUtil.isNotBlank(macFromBind(bind));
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

    /** 日志展示统一使用大写无分隔符 MAC。 */
    private String cleanMacForLog(String mac) {
        if (mac == null) {
            return null;
        }
        String text = mac.trim();
        if (text.length() == 0) {
            return null;
        }
        return text.replace(":", "").replace("-", "").replace(" ", "").toUpperCase(Locale.ROOT);
    }

    private String resolveA4BaseId(StoreDO store, String requestBaseId) {
        String baseId = firstNotBlank(requestBaseId);
        if (StrUtil.isBlank(baseId) && store != null) {
            baseId = firstNotBlank(store.getBaseIdCustomer());
        }
        String clean = LockUtil2.cleanHex(baseId);
        if (StrUtil.isBlank(clean)) {
            return A4_DEFAULT_BASE_ID;
        }
        return LockUtil2.leftPadHex(clean, 4, "A4基准ID");
    }

    /**
     * 生成门锁消息号，等价 profileapi 的 roomService.messageCode(roomId)。
     */
    private String nextDoorLockMessageId(Long storeId, Long roomId, RoomDO room) {
        if (storeId == null || roomId == null || room == null) {
            throw ServiceExceptionUtil.exception0(1_002_090_125, "生成门锁messageId失败：门店或房间为空");
        }
        String oldNumber = StrUtil.trim(room.getDeviceNumber());
        String newNumber;
        if (StrUtil.isBlank(oldNumber)) {
            newNumber = "000001";
        } else {
            if (!oldNumber.matches("\\d{1,6}")) {
                throw ServiceExceptionUtil.exception0(1_002_090_126, "房间deviceNumber格式错误，无法生成门锁messageId：" + oldNumber);
            }
            int num = Integer.parseInt(oldNumber);
            // 对齐 profileapi RoomServiceImpl.messageCode：999999 后回到 000002。
            if (num == 999999) {
                num = 1;
            }
            newNumber = String.format("%06d", num + 1);
        }
        int updateCount = roomMapper.updateRoomDeviceNumber(roomId, storeId, newNumber);
        if (updateCount != 1) {
            throw ServiceExceptionUtil.exception0(1_002_090_127, "更新房间门锁messageId失败");
        }
        room.setDeviceNumber(newNumber);
        return newNumber;
    }

    private String getRoomNoForSend(RoomDO room) {
        return firstNotBlank(room.getBeancommRoomNo(), room.getNickNum(), room.getNum(), room.getName());
    }

    private String getRoomNoForMatch(RoomDO room) {
        return firstNotBlank(room.getBeancommRoomNo(), room.getNickNum(), room.getNum(), room.getName());
    }

    private String firstNotBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (StrUtil.isNotBlank(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private String normalizeRoomNo(String roomNo) {
        if (roomNo == null) {
            return null;
        }
        String text = roomNo.trim();
        text = text.replace("房间", "");
        text = text.replace("房号", "");
        text = text.replace("房", "");
        text = text.replace("号", "");
        text = text.replace("-", "");
        text = text.replace("_", "");
        text = text.replace(" ", "");
        text = text.replace("　", "");
        return text.toUpperCase();
    }

    private void fillRoomLocate(BeancommRoomLocateReqDTO reqDTO, DeviceControlContext ctx) {
        reqDTO.setRoomUuid(ctx.room.getBeancommRoomUuid());
        reqDTO.setHotelId(ctx.store.getBeancommHotelId());
        reqDTO.setRoomNo(getRoomNoForSend(ctx.room));
    }

    private void fillRoomLocate(BeancommRoomControlReqDTO reqDTO, DeviceControlContext ctx) {
        reqDTO.setRoomUuid(ctx.room.getBeancommRoomUuid());
        reqDTO.setHotelId(ctx.store.getBeancommHotelId());
        reqDTO.setRoomNo(getRoomNoForSend(ctx.room));
    }

    private BeancommRemoteControlRespVO buildBaseResp(DeviceControlContext ctx) {
        BeancommRemoteControlRespVO respVO = new BeancommRemoteControlRespVO();
        respVO.setSuccess(false);
        respVO.setStoreId(ctx.store.getId());
        respVO.setRoomId(ctx.room.getId());
        respVO.setOrderId(ctx.orderId);
        respVO.setBindId(ctx.bind.getId());
        respVO.setBeancommHotelId(ctx.store.getBeancommHotelId());
        respVO.setBeancommRoomUuid(ctx.room.getBeancommRoomUuid());
        respVO.setBeancommRoomNo(getRoomNoForSend(ctx.room));
        respVO.setDeviceMac(ctx.deviceMac);
        respVO.setBeancommDeviceType(ctx.bind.getBeancommDeviceType());
        respVO.setBeancommDeviceName(ctx.bind.getBeancommDeviceName());
        fillPowerFromRoom(ctx, respVO);
        return respVO;
    }

    /**
     * 状态查询成功后，把电量同步到响应和 h_room.power。
     *
     * <p>说明：远程开锁 B4 回包里有电量，/room/status 有些设备也会带 battery/power。
     * 页面展示房间电量主要读 h_room.power，所以只把电量写到 Mongo 日志是不够的，必须同步到房间表。</p>
     */
    private void refreshRoomPowerFromStatus(DeviceControlContext ctx,
                                            Map<String, Object> status,
                                            BeancommRemoteControlRespVO respVO) {
        Integer power = extractPower(status);
        if (power == null) {
            return;
        }
        applyPowerToResp(respVO, power, LocalDateTime.now());
        updateRoomPower(ctx, power);
    }

    private void fillPowerFromRoom(DeviceControlContext ctx, BeancommRemoteControlRespVO respVO) {
        if (respVO == null || respVO.getPower() != null || ctx == null || ctx.room == null) {
            return;
        }
        Integer power = normalizePower(ctx.room.getPower());
        if (power != null) {
            applyPowerToResp(respVO, power, null);
        }
    }


    /**
     * 电量统一格式化
     *
     * 数据来源：
     * 1. RCU B4回包剩余电量
     * 2. h_room历史保存电量
     *
     * 统一返回0-100百分比
     */
    private Integer normalizePower(Object value) {

        if (value == null) {
            return null;
        }


        Integer power;


        try {

            if (value instanceof Integer) {

                power = (Integer) value;

            } else {

                String str = String.valueOf(value).trim();

                if (str.isEmpty()) {
                    return null;
                }


                // 十六进制
                if (str.startsWith("0x")
                        || str.startsWith("0X")) {

                    power = Integer.parseInt(
                            str.substring(2),
                            16
                    );

                } else {

                    power = Integer.parseInt(str);

                }
            }


        } catch (Exception e) {

            log.warn(
                    "门锁电量格式异常 value={}",
                    value
            );

            return null;
        }



        /**
         * RCU协议:
         *
         * FF代表无效
         */
        if (power == 255) {
            return null;
        }


        /**
         * 保护异常数据
         */
        if (power < 0) {
            return null;
        }


        /**
         * 有些历史数据可能超过100
         */
        if (power > 100) {

            log.warn(
                    "门锁电量超过100，修正 power={}",
                    power
            );

            return 100;
        }


        return power;
    }


    private void copyLatestPower(BeancommRemoteControlRespVO target, BeancommRemoteControlRespVO source) {
        if (target == null || source == null || source.getPower() == null) {
            return;
        }
        target.setPower(source.getPower());
        target.setPowerText(source.getPowerText());
        target.setPowerReportTime(source.getPowerReportTime());
    }

    private void applyPowerToResp(BeancommRemoteControlRespVO respVO, Integer power, LocalDateTime reportTime) {
        if (respVO == null || power == null) {
            return;
        }
        respVO.setPower(power);
        respVO.setPowerText(power + "%");
        respVO.setPowerReportTime(reportTime);
    }

    private void updateRoomPower(DeviceControlContext ctx, Integer power) {
        if (ctx == null || ctx.room == null || ctx.store == null || power == null) {
            return;
        }
        try {
            int rows = roomMapper.update(null, new LambdaUpdateWrapper<RoomDO>()
                    .set(RoomDO::getPower, String.valueOf(power))
                    .eq(RoomDO::getId, ctx.room.getId())
                    .eq(RoomDO::getStoreId, ctx.store.getId())
                    .eq(RoomDO::getDeleted, false));
            if (rows > 0) {
                ctx.room.setPower(String.valueOf(power));
            }
            log.info("[BeancommOpenService][updateRoomPower][同步房间电量][storeId={}, roomId={}, bindId={}, mac={}, power={}, rows={}]",
                    ctx.store.getId(), ctx.room.getId(), ctx.bind == null ? null : ctx.bind.getId(), ctx.deviceMac, power, rows);
        } catch (Exception e) {
            log.warn("[BeancommOpenService][updateRoomPower][同步房间电量失败][storeId={}, roomId={}, bindId={}, mac={}, power={}, error={}]",
                    ctx.store == null ? null : ctx.store.getId(), ctx.room.getId(),
                    ctx.bind == null ? null : ctx.bind.getId(), ctx.deviceMac, power, e.getMessage(), e);
        }
    }

    /**
     * 从 RCU 控制响应里优先解析 B4 回包电量。
     *
     * <p>注意：/room/control 的返回结构不一定把电量命名成 power/battery，很多时候只是把门锁
     * B4 原始帧塞到 data/raw/payload/result 等字段里。因此这里先按协议帧取 B4 第 6 个字节，
     * 再兜底按常见 power/battery 字段取值。</p>
     */
    private void refreshRoomPowerFromRcuOpenResponse(DeviceControlContext ctx,
                                                     BeancommOpenResponse<?> openResp,
                                                     BeancommRemoteControlRespVO respVO,
                                                     Map<String, Object> responsePayload) {
        Integer power = extractB4Power(openResp == null ? null : openResp.getData());
        if (power == null && openResp != null) {
            power = extractB4Power(JsonUtils.toJsonString(openResp));
        }
        if (power == null) {
            power = extractPower(openResp == null ? null : openResp.getData());
        }
        if (power == null) {
            return;
        }

        applyPowerToResp(respVO, power, nowBeijingTime());
        updateRoomPower(ctx, power);
        if (responsePayload != null) {
            responsePayload.put("power", power);
            responsePayload.put("powerText", power + "%");
            responsePayload.put("powerSource", "RCU_B4_REMAINING_BATTERY");
        }
    }

    private Integer extractPower(Object value) {
        return extractPower(value, true);
    }

    @SuppressWarnings("unchecked")
    private Integer extractPower(Object value, boolean allowPrimitive) {
        if (value == null) {
            return null;
        }
        Integer b4Power = extractB4Power(value);
        if (b4Power != null) {
            return b4Power;
        }
        if (value instanceof Number || value instanceof String) {
            return allowPrimitive ? normalizePower(value) : null;
        }
        if (value instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) value;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (entry.getKey() == null) {
                    continue;
                }
                String key = String.valueOf(entry.getKey()).trim();
                if (POWER_STATUS_KEYS.contains(key)) {
                    Integer power = normalizePower(entry.getValue());
                    if (power != null) {
                        return power;
                    }
                }
                if (RCU_RAW_PACKET_KEYS.contains(key)) {
                    Integer power = extractB4Power(entry.getValue());
                    if (power != null) {
                        return power;
                    }
                }
            }
            for (Object child : map.values()) {
                if (child instanceof Map || child instanceof Collection) {
                    Integer power = extractPower(child, false);
                    if (power != null) {
                        return power;
                    }
                } else if (child instanceof String) {
                    Integer power = extractB4Power(child);
                    if (power != null) {
                        return power;
                    }
                }
            }
        }
        if (value instanceof Collection) {
            for (Object child : (Collection<?>) value) {
                Integer power = extractPower(child, false);
                if (power != null) {
                    return power;
                }
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private Integer extractB4Power(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof String) {
            return parseB4PowerFromText((String) value);
        }
        if (value instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) value;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (entry.getKey() == null) {
                    continue;
                }
                String key = String.valueOf(entry.getKey()).trim();
                if (RCU_RAW_PACKET_KEYS.contains(key)) {
                    Integer power = extractB4Power(entry.getValue());
                    if (power != null) {
                        return power;
                    }
                }
            }
            for (Object child : map.values()) {
                if (child instanceof Map || child instanceof Collection || child instanceof String) {
                    Integer power = extractB4Power(child);
                    if (power != null) {
                        return power;
                    }
                }
            }
        }
        if (value instanceof Collection) {
            for (Object child : (Collection<?>) value) {
                Integer power = extractB4Power(child);
                if (power != null) {
                    return power;
                }
            }
        }
        return null;
    }

    private String normalizeHexPayload(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("0x", "")
                .replace("0X", "")
                .replaceAll("[^0-9A-Fa-f]", "")
                .toUpperCase(Locale.ROOT);
    }

    private Integer parseB4PowerFromText(String text) {
        String hex = normalizeHexPayload(text);
        if (hex.length() < RCU_B4_FRAME_HEX_LENGTH) {
            return null;
        }
        for (int i = 0; i <= hex.length() - RCU_B4_FRAME_HEX_LENGTH; i += 2) {
            if (!"B4".equalsIgnoreCase(hex.substring(i, i + 2))) {
                continue;
            }
            String frame = hex.substring(i, i + RCU_B4_FRAME_HEX_LENGTH);
            String powerHex = frame.substring(RCU_B4_POWER_HEX_START, RCU_B4_POWER_HEX_END);
            try {
                Integer power = normalizePower(Integer.parseInt(powerHex, 16));
                if (power != null) {
                    log.info("[BeancommOpenService][parseB4PowerFromText][解析RCU B4剩余电量][frame={}, powerHex={}, power={}]",
                            frame, powerHex, power);
                    return power;
                }
            } catch (Exception ignore) {
                return null;
            }
        }
        return null;
    }

    /** 请求 RCU 网关接口时使用的小写 MAC。 */
    private String normalizeBeancommMac(String mac) {
        if (mac == null) {
            return null;
        }
        String text = mac.trim();
        if (text.length() == 0) {
            return null;
        }
        return text.replace(":", "").replace("-", "").replace(" ", "").toLowerCase();
    }

    private String resolveRcuDownPlatformSource(String platformSource) {
        String value = StrUtil.trimToNull(platformSource);
        if (StrUtil.equalsIgnoreCase(value, LockLogPlatformConstants.PLATFORM_C_CLIENT_RCU)) {
            return LockLogPlatformConstants.PLATFORM_C_CLIENT_RCU;
        }
        if (StrUtil.equalsIgnoreCase(value, LockLogPlatformConstants.PLATFORM_ADMIN_RCU)) {
            return LockLogPlatformConstants.PLATFORM_ADMIN_RCU;
        }
        // 管理后台直接点击 RCU 开锁不会传 platformSource，默认记为“后台RCU下发”。
        return LockLogPlatformConstants.PLATFORM_ADMIN_RCU;
    }

    private String resolveRcuDownSourceText(String platformSource) {
        if (StrUtil.equalsIgnoreCase(platformSource, LockLogPlatformConstants.PLATFORM_C_CLIENT_RCU)) {
            return "C端RCU下发";
        }
        if (StrUtil.equalsIgnoreCase(platformSource, LockLogPlatformConstants.PLATFORM_ADMIN_RCU)) {
            return "后台RCU下发";
        }
        return "RCU网关下发";
    }

    private String resolveRcuDownUploadUser(String platformSource, String uploadUser) {
        String value = StrUtil.trimToNull(uploadUser);
        if (StrUtil.equalsIgnoreCase(platformSource, LockLogPlatformConstants.PLATFORM_C_CLIENT_RCU) && StrUtil.isNotBlank(value)) {
            return value;
        }
        return firstNotBlank(value, currentLoginUsername());
    }

    private void saveBeancommTimeSyncCommandLog(DeviceControlContext ctx,
                                                DoorLockA0Command a0Command,
                                                BeancommOpenResponse<Object> openResp,
                                                String targetName,
                                                LocalDateTime commandTriggerTime,
                                                String requestPlatformSource,
                                                String uploadUser) {
        if (ctx == null || a0Command == null) {
            return;
        }
        try {
            LogSaveReqVO logVO = new LogSaveReqVO();
            logVO.setStoreId(ctx.store == null ? null : ctx.store.getId());
            logVO.setDeviceId(ctx.room == null ? null : ctx.room.getId());
            logVO.setRoom(ctx.room == null ? null : getRoomNoForSend(ctx.room));
            String resolvedPlatformSource = resolveRcuDownPlatformSource(requestPlatformSource);
            logVO.setType(1);
            logVO.setLogScene("BEANCOMM_SEND");
            logVO.setPlatformSource(resolvedPlatformSource);
            logVO.setCmd("A0");
            logVO.setSendCmd(a0Command.commandHex);
            logVO.setMessageId(a0Command.messageId);
            logVO.setSource(resolveRcuDownSourceText(resolvedPlatformSource));
            logVO.setPhone(resolveRcuDownUploadUser(resolvedPlatformSource, uploadUser));
            logVO.setExecuteResult(openResp == null ? null : (openResp.getCode() == null ? "RCU网关返回" : "RCU网关返回code=" + openResp.getCode()));
            // A0 的内容是“当前 UTC 时间”，但为了与 A4 同一批下发在列表中靠近，发生时间仍取点击触发时刻。
            logVO.setSendTime(commandTriggerTime);
            logVO.setLockEventTime(commandTriggerTime);
            String logDeviceMac = firstNotBlank(cleanMacForLog(a0Command.lockMac), resolveRoomDoorLockMacForLog(ctx), cleanMacForLog(ctx.deviceMac));
            logVO.setDeviceMac(logDeviceMac);
            logVO.setFunctionMode("TIME_SYNC");
            logVO.setContent(a0Command.commandHex);
            logVO.setContentStr(buildBeancommA0Description(ctx, a0Command, targetName, logDeviceMac));
            logVO.setDescription(logVO.getContentStr());
            writeRcuCommandLog(ctx, logVO);
        } catch (Exception ex) {
            log.error("[BeancommOpenService][saveBeancommTimeSyncCommandLog][写入Mongo门锁日志失败][storeId={}, roomId={}, bindId={}, data={}, error={}]",
                    ctx.store == null ? null : ctx.store.getId(),
                    ctx.room == null ? null : ctx.room.getId(),
                    ctx.bind == null ? null : ctx.bind.getId(),
                    a0Command.commandHex,
                    ex.getMessage(), ex);
        }
    }

    private void saveBeancommDownCommandLog(DeviceControlContext ctx,
                                            String commandName,
                                            DoorLockA4Command a4Command,
                                            BeancommOpenResponse<Object> openResp,
                                            String targetName,
                                            LocalDateTime commandTriggerTime,
                                            String requestPlatformSource,
                                            String uploadUser) {
        saveBeancommDownCommandLog(ctx, commandName, a4Command, openResp, targetName, commandTriggerTime,
                requestPlatformSource, uploadUser, 0);
    }

    private void saveBeancommDownCommandLog(DeviceControlContext ctx,
                                            String commandName,
                                            DoorLockA4Command a4Command,
                                            BeancommOpenResponse<Object> openResp,
                                            String targetName,
                                            LocalDateTime commandTriggerTime,
                                            String requestPlatformSource,
                                            String uploadUser,
                                            int retryIndex) {
        if (ctx == null || a4Command == null) {
            return;
        }
        try {
            LogSaveReqVO logVO = new LogSaveReqVO();
            logVO.setStoreId(ctx.store == null ? null : ctx.store.getId());
            logVO.setDeviceId(ctx.room == null ? null : ctx.room.getId());
            logVO.setRoom(ctx.room == null ? null : getRoomNoForSend(ctx.room));
            String resolvedPlatformSource = resolveRcuDownPlatformSource(requestPlatformSource);
            logVO.setType(1);
            logVO.setLogScene("BEANCOMM_SEND");
            logVO.setPlatformSource(resolvedPlatformSource);
            logVO.setCmd("A4");
            logVO.setSendCmd(a4Command.commandHex);
            logVO.setMessageId(a4Command.messageId);
            logVO.setSource(resolveRcuDownSourceText(resolvedPlatformSource));
            // 后台主动通过 RCU 下发开锁指令时展示后台用户名；C端兜底 RCU 下发时展示住客手机号。
            logVO.setPhone(resolveRcuDownUploadUser(resolvedPlatformSource, uploadUser));
            logVO.setExecuteResult(openResp == null ? null : (openResp.getCode() == null ? "RCU网关返回" : "RCU网关返回code=" + openResp.getCode()));
            // 兼容旧字段 sendTime：这里保存后台触发下发时间，而不是 A4 validUtc。
            // A4 validUtc 是有效期截止时间，不能作为门锁发生时间，否则会出现“发生时间晚于响应时间”。
            logVO.setSendTime(commandTriggerTime);
            logVO.setLockEventTime(commandTriggerTime);
            String logDeviceMac = firstNotBlank(cleanMacForLog(a4Command.lockMac), resolveRoomDoorLockMacForLog(ctx), cleanMacForLog(ctx.deviceMac));
            logVO.setDeviceMac(logDeviceMac);
            logVO.setFunctionMode(a4Command.functionMode);
            logVO.setContent(a4Command.commandHex);
            String description = buildBeancommA4Description(ctx, commandName, a4Command, targetName, logDeviceMac);
            if (retryIndex > 0) {
                description += "，重试标记=第" + retryIndex + "次自动重发"
                        + "，重试原因=首次A4下发后未匹配到门锁B1真实执行记录";
                logVO.setExecuteResult((StrUtil.blankToDefault(logVO.getExecuteResult(), "RCU网关返回"))
                        + "；自动重发A4=" + retryIndex);
            }
            logVO.setContentStr(description);
            logVO.setDescription(logVO.getContentStr());
            writeRcuCommandLog(ctx, logVO);
        } catch (Exception ex) {
            log.error("[BeancommOpenService][saveBeancommDownCommandLog][写入Mongo门锁日志失败][storeId={}, roomId={}, bindId={}, commandName={}, data={}, error={}]",
                    ctx.store == null ? null : ctx.store.getId(),
                    ctx.room == null ? null : ctx.room.getId(),
                    ctx.bind == null ? null : ctx.bind.getId(),
                    commandName,
                    a4Command.commandHex,
                    ex.getMessage(), ex);
        }
    }

    private void saveDirectPassthroughLog(DeviceControlContext ctx, String inputHex, LocalDateTime at) {
        if (inputHex == null) return;
        String raw = inputHex.toUpperCase(Locale.ROOT);
        if (!raw.matches("A[0-9A-F](?:[0-9A-F]{2}){0,248}")) return;
        try {
            LogSaveReqVO details = new LogSaveReqVO();
            details.setStoreId(ctx.store.getId());
            details.setRoom(getRoomNoForSend(ctx.room));
            details.setType(1);
            details.setCmd(raw.substring(0, 2));
            details.setSendCmd(raw);
            details.setSendTime(at);
            details.setLockEventTime(at);
            details.setLogScene("BEANCOMM_SEND");
            details.setPlatformSource(LockLogPlatformConstants.PLATFORM_ADMIN_RCU);
            details.setSource("后台RCU透传下发");
            details.setDescription("RCU网关门锁透传指令");
            details.setContent(raw);
            details.setContentStr(raw);
            writeRcuCommandLog(ctx, details);
        } catch (RuntimeException ex) {
            log.warn("[门锁日志][RCU透传下发审计失败 roomId={}]", ctx.room.getId(), ex);
        }
    }

    private void writeRcuCommandLog(DeviceControlContext ctx, LogSaveReqVO details) {
        if (ctx.store == null || ctx.store.getTenantId() == null || ctx.room == null) {
            logService.createLog(details);
            return;
        }
        RoomDeviceBindDO lock = selectBestDoorLockBindForLog(ctx.store.getId(), ctx.room.getId());
        if (lock == null && isDoorLockLikeBind(ctx.bind)) lock = ctx.bind;
        String mac = cleanMacForLog(macFromBind(lock));
        String raw = StrUtil.blankToDefault(details.getContent(), "").toUpperCase(Locale.ROOT);
        if (mac == null || !mac.matches("[0-9A-F]{12}") || !raw.matches("A[0-9A-F](?:[0-9A-F]{2}){0,248}")) {
            logService.createLog(details);
            return;
        }
        details.setDeviceMac(mac);
        details.setRoom(StrUtil.blankToDefault(ctx.room.getNum(), details.getRoom()));
        String source = GatewayAuditContextResolver.lockLogSource(GatewayAuditContextResolver.resolve(null));
        if ("C".equals(source)) {
            details.setPlatformSource(LockLogPlatformConstants.PLATFORM_C_CLIENT_RCU);
        } else if ("PC".equals(source)) {
            details.setPlatformSource(LockLogPlatformConstants.PLATFORM_ADMIN_RCU);
            details.setPhone(currentLoginUsername());
        }
        boolean compactA4 = raw.length() == 20 && raw.startsWith("A4");
        if (compactA4) details.setMessageId(raw.substring(2, 8));
        String idPrefix = compactA4 ? "rcu-a4-" + details.getMessageId() + "-" : "rcu-";
        String exchangeId = idPrefix + UUID.randomUUID();
        try {
            unifiedLockLogService.recordGatewaySend(ctx.store.getTenantId().longValue(), ctx.store.getId(),
                    lock.getDeviceId(), details.getRoom(), mac, StrUtil.blankToDefault(source, "UNKNOWN"),
                    exchangeId, raw, details.getSendTime().toInstant(ZoneOffset.ofHours(8)), details);
        } catch (RuntimeException ex) {
            logService.createLog(details);
            log.warn("[门锁日志][RCU下发仅写入兼容日志][exchangeId={}]", exchangeId, ex);
        }
    }

    /**
     * 获取当前登录用户名，专门用于门锁日志“上传用户”展示。
     *
     * <p>业务要求：后台谁操作的，就写谁的具体用户名。
     * 所以这里固定取 username，不取 nickname / displayName，避免页面显示成昵称或空值。</p>
     */
    private String currentLoginUsername() {
        try {
            return StrUtil.blankToDefault(SecurityFrameworkUtils.getLoginUsername(), "system");
        } catch (Exception ex) {
            return "system";
        }
    }

    private String buildBeancommA0Description(DeviceControlContext ctx,
                                              DoorLockA0Command a0Command,
                                              String targetName,
                                              String logDeviceMac) {
        return "RCU网关下发门锁对时指令：下发通道=RCU网关"
                + "，目标设备=" + targetName
                + "，房间=" + (ctx == null || ctx.room == null ? "-" : getRoomNoForSend(ctx.room))
                + "，门锁MAC=" + StrUtil.blankToDefault(logDeviceMac, "-")
                + "，透传设备MAC=" + (ctx == null ? null : cleanMacForLog(ctx.deviceMac))
                + "，动作=门锁对时"
                + "，指令头=A0"
                + "，指令序号=" + a0Command.messageId
                + "，下发指令=" + a0Command.commandHex
                + "，当前UTC时间=" + formatA0UtcTime(a0Command.utcTime)
                + "，协议=" + a0Command.protocolMode
                + "，原始数据=" + a0Command.commandHex;
    }

    private String buildBeancommA4Description(DeviceControlContext ctx,
                                              String commandName,
                                              DoorLockA4Command a4Command,
                                              String targetName,
                                              String logDeviceMac) {
        return "RCU网关下发门锁干接点开锁指令：下发通道=RCU网关"
                + "，目标设备=" + targetName
                + "，房间=" + (ctx == null || ctx.room == null ? "-" : getRoomNoForSend(ctx.room))
                + "，门锁MAC=" + StrUtil.blankToDefault(logDeviceMac, "-")
                + "，透传设备MAC=" + (ctx == null ? null : cleanMacForLog(ctx.deviceMac))
                + "，动作=" + commandName
                + "，指令头=A4"
                + "，指令序号=" + a4Command.messageId
                + "，下发指令=" + a4Command.commandHex
                + "，有效期截止时间=" + formatA4ValidTime(a4Command.validUtcTime)
                + "，功能模式=" + beancommA4FunctionModeName(a4Command.functionMode) + "(" + a4Command.functionMode + ")"
                + "，原始数据=" + a4Command.commandHex;
    }

    private String formatA0UtcTime(String utcHex) {
        LocalDateTime utcTime = utcHexToLocalDateTime(utcHex);
        if (utcTime == null) {
            return StrUtil.blankToDefault(utcHex, "-");
        }
        return utcTime.plusHours(8).format(BEIJING_DATE_TIME_FORMATTER);
    }

    private String formatA4ValidTime(String utcHex) {
        LocalDateTime utcTime = utcHexToLocalDateTime(utcHex);
        if (utcTime == null) {
            return StrUtil.blankToDefault(utcHex, "-");
        }
        return utcTime.plusHours(8).format(BEIJING_DATE_TIME_FORMATTER);
    }

    private String beancommA4FunctionModeName(String functionMode) {
        if (A4_EMERGENCY_OPEN_FUNCTION_MODE.equalsIgnoreCase(functionMode)) {
            return "开锁-干接点应急权限";
        }
        if (A4_NORMAL_OPEN_FUNCTION_MODE.equalsIgnoreCase(functionMode)) {
            return "开锁-干接点普通权限";
        }
        return "未知功能模式";
    }

    private LocalDateTime nowBeijingTime() {
        return LocalDateTime.ofInstant(Instant.now(), ZoneOffset.ofHours(8));
    }

    private LocalDateTime utcHexToLocalDateTime(String utcHex) {
        if (StrUtil.isBlank(utcHex)) {
            return null;
        }
        try {
            long second = Long.parseUnsignedLong(utcHex, 16);
            return LocalDateTime.ofInstant(Instant.ofEpochSecond(second), ZoneOffset.UTC);
        } catch (Exception ex) {
            return null;
        }
    }

    private static class DoorLockA0Command {
        private String commandHex;
        private String lockMac;
        private String messageId;
        private String utcTime;
        private String protocolMode;
    }

    private static class DoorLockA4Command {
        private String commandHex;
        private String lockMac;
        private String messageId;
        private String baseId;
        private String functionMode;
        private String validUtcTime;
        private Integer validSeconds;
        private String protocolMode;
        private String legacyFullA4Hex;
        private Integer legacyFullA4Bytes;
    }

    private static class DeviceControlContext {
        private StoreDO store;
        private RoomDO room;
        private Long orderId;
        private RoomDeviceBindDO bind;
        private String deviceMac;
    }
}
