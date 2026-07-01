package com.nexloko.lkl.module.hotel.service.beancomm;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommDeviceControlReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommDevicePassthroughReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommDoorLockPassthroughReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommPlugCardControlReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommRemoteControlRespVO;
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
import com.nexloko.lkl.module.hotel.util.LockUtil2;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.*;

/**
 * 翼数开放平台设备控制服务。
 *
 * 说明：
 * 1. 控制时优先使用 h_room_device_bind.beancomm_mac，且统一小写，避免翼数按 MAC 精确匹配时返回 34001 未找到设备；
 * 2. 通用接口支持文档明确的 /room/control action；
 * 3. 网关、门磁这类状态设备默认只展示/查状态，不允许控制。
 */
@Slf4j
@Service
@Validated
public class BeancommOpenServiceImpl implements BeancommOpenService {

    private static final String BEANCOMM_TYPE_PLUG_CARD = "plug_card";
    private static final String ACTION_TURN_ON = "turn_on";
    private static final String ACTION_TURN_OFF = "turn_off";
    private static final String ACTION_PASSTHROUGH = "passthrough";
    private static final String BIND_ROLE_POWER_SWITCH = "POWER_SWITCH";
    private static final String BIND_ROLE_MASTER_LOCK = "MASTER_LOCK";
    private static final String BIND_ROLE_DOOR_LOCK_MODULE = "DOOR_LOCK_MODULE";
    private static final String COMMAND_OPEN = "open";
    private static final String COMMAND_CLOSE = "close";
    private static final String A4_OPEN_FUNCTION_MODE = "02";
    private static final String A4_CLOSE_FUNCTION_MODE = "04";
    private static final String A4_DEFAULT_BUILD_NUM = "00";
    private static final String A4_DEFAULT_FLOOR_NUM = "0000";
    private static final String A4_DEFAULT_BASE_ID = "00000000";
    private static final int A4_DEFAULT_VALID_SECONDS = 10;
    private static final int PASSTHROUGH_MAX_HEX_LENGTH = 24;
    /** 翼数透传文档限制：payload.data 最大 12 字节，也就是 24 个 HEX 字符。 */
    private static final int PLUG_CARD_PASSTHROUGH_MAX_BYTES = 12;
    private static final int PLUG_CARD_PASSTHROUGH_MAX_HEX_LENGTH = PLUG_CARD_PASSTHROUGH_MAX_BYTES * 2;
    /**
     * 插卡取电透传门锁控制当前默认使用 12 字节短帧，避免超过翼数 passthrough buffer 最大 12 字节限制。
     * 原 20 字节完整 A4 指令逻辑保留在 resolvePlugCardPassthroughDataLegacyFullA4(...)，不删除，便于回退或对比。
     */
    private static final String PLUG_CARD_PASSTHROUGH_PROTOCOL_A4_SHORT_12 = "A4_SHORT_12";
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

    @Resource
    private BeancommOpenClient beancommOpenClient;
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

        String passthroughTraceId = ACTION_PASSTHROUGH.equals(action)
                ? buildPassthroughTraceId(ctx, String.valueOf(payload.get("data")))
                : null;

        log.info("[BeancommOpenService][controlDevice][下发前][storeId={}, roomId={}, bindId={}, orderId={}, hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}, action={}, traceId={}, payload={}]",
                reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), reqVO.getOrderId(), ctx.store.getBeancommHotelId(),
                ctx.room.getBeancommRoomUuid(), getRoomNoForSend(ctx.room), ctx.bind.getBeancommDeviceType(), ctx.deviceMac, action, passthroughTraceId, JsonUtils.toJsonString(payload));
        BeancommOpenResponse<Object> openResp;
        try {
            openResp = beancommOpenClient.post("/room/control", request, Object.class);
        } catch (Exception e) {
            log.info("[BeancommOpenService][controlDevice][下发异常][storeId={}, roomId={}, bindId={}, type={}, mac={}, action={}, traceId={}, payload={}, error={}]",
                    reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), ctx.bind.getBeancommDeviceType(), ctx.deviceMac,
                    action, passthroughTraceId, JsonUtils.toJsonString(payload), e.getMessage(), e);
            throw e;
        }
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
                ? "翼数" + getBeancommDeviceTypeName(ctx) + "透传指令已下发，翼数已返回成功"
                : "翼数设备控制指令已下发");

        Exception statusException = null;
        try {
            BeancommRemoteControlRespVO latest = getDeviceStatus(reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), reqVO.getOrderId());
            respVO.setStatus(latest.getStatus());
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
        DoorLockA4Command a4Command = resolvePlugCardPassthroughData(ctx, command);
        int commandBytes = countHexBytes(a4Command.commandHex);
        if (commandBytes > PLUG_CARD_PASSTHROUGH_MAX_BYTES) {
            throw ServiceExceptionUtil.exception0(1_002_090_130,
                    "插卡取电透传指令超过翼数 12 字节限制：" + commandBytes + " 字节，data=" + a4Command.commandHex);
        }
        String traceId = buildPassthroughTraceId(ctx, a4Command.commandHex);

        Map<String, Object> requestPayload = new LinkedHashMap<>();
        requestPayload.put("data", a4Command.commandHex);

        BeancommRoomControlReqDTO request = new BeancommRoomControlReqDTO();
        fillRoomLocate(request, ctx);
        request.setAction(ACTION_PASSTHROUGH);
        // 透传目标是当前房间已有的插卡取电设备，mac 必须使用插卡取电自己的翼数 MAC。
        request.setMac(ctx.deviceMac);
        request.setPayload(requestPayload);

        log.info("[BeancommOpenService][controlPlugCardPassthrough][下发前][storeId={}, roomId={}, bindId={}, orderId={}, command={}, hotelId={}, roomUuid={}, roomNo={}, plugCardType={}, plugCardMac={}, action={}, traceId={}, protocol={}, commandBytes={}, lockMac={}, messageId={}, baseId={}, functionMode={}, validUtc={}, data={}, legacyFullA4Bytes={}, legacyFullA4={}, request={}]",
                reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), reqVO.getOrderId(), command, ctx.store.getBeancommHotelId(),
                ctx.room.getBeancommRoomUuid(), getRoomNoForSend(ctx.room), ctx.bind.getBeancommDeviceType(), ctx.deviceMac, ACTION_PASSTHROUGH,
                traceId, a4Command.protocolMode, commandBytes, a4Command.lockMac, a4Command.messageId, a4Command.baseId, a4Command.functionMode, a4Command.validUtcTime,
                a4Command.commandHex, a4Command.legacyFullA4Bytes, a4Command.legacyFullA4Hex, JsonUtils.toJsonString(request));

        BeancommOpenResponse<Object> openResp;
        try {
            openResp = beancommOpenClient.post("/room/control", request, Object.class);
        } catch (Exception e) {
            log.info("[BeancommOpenService][controlPlugCardPassthrough][下发异常][storeId={}, roomId={}, bindId={}, command={}, plugCardMac={}, traceId={}, data={}, request={}, error={}]",
                    reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), command, ctx.deviceMac, traceId,
                    a4Command.commandHex, JsonUtils.toJsonString(request), e.getMessage(), e);
            throw e;
        }

        Map<String, Object> changeMessage = buildPassthroughChangeMessage(ctx, requestPayload);
        log.info("[BeancommOpenService][controlPlugCardPassthrough][翼数返回][storeId={}, roomId={}, bindId={}, command={}, plugCardMac={}, traceId={}, response={}]",
                reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), command, ctx.deviceMac, traceId, JsonUtils.toJsonString(openResp));
        log.info("[BeancommOpenService][controlPlugCardPassthrough][回传消息][storeId={}, roomId={}, bindId={}, command={}, plugCardMac={}, traceId={}, message={}]",
                reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), command, ctx.deviceMac, traceId, JsonUtils.toJsonString(changeMessage));

        BeancommRemoteControlRespVO respVO = buildBaseResp(ctx);
        respVO.setSuccess(true);
        respVO.setAction(ACTION_PASSTHROUGH);

        Map<String, Object> responsePayload = new LinkedHashMap<>(requestPayload);
        responsePayload.put("command", command);
        responsePayload.put("commandName", COMMAND_OPEN.equals(command) ? "透传开门" : "透传关门");
        responsePayload.put("protocolMode", a4Command.protocolMode);
        responsePayload.put("commandBytes", commandBytes);
        responsePayload.put("maxBytes", PLUG_CARD_PASSTHROUGH_MAX_BYTES);
        responsePayload.put("traceId", traceId);
        responsePayload.put("messageId", a4Command.messageId);
        responsePayload.put("lockMac", a4Command.lockMac);
        responsePayload.put("baseId", a4Command.baseId);
        responsePayload.put("functionMode", a4Command.functionMode);
        responsePayload.put("validUtc", a4Command.validUtcTime);
        responsePayload.put("validSeconds", a4Command.validSeconds);
        responsePayload.put("legacyFullA4Hex", a4Command.legacyFullA4Hex);
        responsePayload.put("legacyFullA4Bytes", a4Command.legacyFullA4Bytes);
        responsePayload.put("request", request);
        responsePayload.put("beancommResponse", openResp);
        responsePayload.put("changeMessage", changeMessage);
        respVO.setPayload(responsePayload);
        respVO.setMessage(COMMAND_OPEN.equals(command) ? "插卡取电透传开门 12 字节短指令已自动生成并下发，翼数已返回成功" : "插卡取电透传关门 12 字节短指令已自动生成并下发，翼数已返回成功");

        try {
            BeancommRemoteControlRespVO latest = getDeviceStatus(reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), reqVO.getOrderId());
            respVO.setStatus(latest.getStatus());
            log.info("[BeancommOpenService][controlPlugCardPassthrough][状态回查成功][storeId={}, roomId={}, bindId={}, command={}, plugCardMac={}, traceId={}, status={}]",
                    reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), command, ctx.deviceMac, traceId, JsonUtils.toJsonString(latest.getStatus()));
        } catch (Exception e) {
            log.info("[BeancommOpenService][controlPlugCardPassthrough][状态回查失败][storeId={}, roomId={}, bindId={}, command={}, plugCardMac={}, traceId={}, error={}]",
                    reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), command, ctx.deviceMac, traceId, e.getMessage(), e);
        }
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
            respVO.setMessage("未查询到该翼数设备状态，请确认房间设备同步关系");
        } else {
            respVO.setMessage("查询成功");
            respVO.setStatus(target.getStatus());
        }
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

        String command = normalizeDoorLockCommand(reqVO.getCommand());
        DoorLockA4Command doorLockA4Command = resolveDoorLockPassthroughData(ctx, reqVO, command);

        Map<String, Object> requestPayload = new LinkedHashMap<>();
        requestPayload.put("data", doorLockA4Command.commandHex);

        Map<String, Object> responsePayload = new LinkedHashMap<>(requestPayload);
        responsePayload.put("messageId", doorLockA4Command.messageId);
        responsePayload.put("lockMac", doorLockA4Command.lockMac);
        responsePayload.put("baseId", doorLockA4Command.baseId);
        responsePayload.put("functionMode", doorLockA4Command.functionMode);
        responsePayload.put("validUtc", doorLockA4Command.validUtcTime);
        responsePayload.put("validSeconds", doorLockA4Command.validSeconds);

        BeancommRoomControlReqDTO request = new BeancommRoomControlReqDTO();
        fillRoomLocate(request, ctx);
        request.setAction(ACTION_PASSTHROUGH);
        request.setMac(ctx.deviceMac);
        request.setPayload(requestPayload);

        log.info("[BeancommOpenService][controlDoorLockPassthrough][下发前][storeId={}, roomId={}, bindId={}, orderId={}, command={}, hotelId={}, roomUuid={}, roomNo={}, type={}, passthroughMac={}, lockMac={}, messageId={}, baseId={}, functionMode={}, validUtc={}, data={}]",
                reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), reqVO.getOrderId(), command, ctx.store.getBeancommHotelId(),
                ctx.room.getBeancommRoomUuid(), getRoomNoForSend(ctx.room), ctx.bind.getBeancommDeviceType(), ctx.deviceMac,
                doorLockA4Command.lockMac, doorLockA4Command.messageId, doorLockA4Command.baseId,
                doorLockA4Command.functionMode, doorLockA4Command.validUtcTime, doorLockA4Command.commandHex);
        beancommOpenClient.post("/room/control", request, Object.class);
        log.info("[BeancommOpenService][controlDoorLockPassthrough][下发成功][storeId={}, roomId={}, bindId={}, command={}, passthroughMac={}, lockMac={}, messageId={}, data={}]",
                reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), command, ctx.deviceMac,
                doorLockA4Command.lockMac, doorLockA4Command.messageId, doorLockA4Command.commandHex);

        BeancommRemoteControlRespVO respVO = buildBaseResp(ctx);
        respVO.setSuccess(true);
        respVO.setAction(ACTION_PASSTHROUGH);
        respVO.setPayload(responsePayload);
        respVO.setMessage(COMMAND_OPEN.equals(command) ? "门锁透传开门指令已下发" : "门锁透传关门指令已下发");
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
            throw ServiceExceptionUtil.exception0(1_002_090_104, "当前门店未配置翼数酒店ID，请先完成 h_store.beancomm_hotel_id 映射");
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
            throw ServiceExceptionUtil.exception0(1_002_090_112, "翼数设备绑定不存在或已删除");
        }

        RoomDO room = roomMapper.selectByIdAndStoreIdCard(bind.getRoomId(), storeId);
        if (room == null) {
            throw ServiceExceptionUtil.exception0(1_002_090_113, "设备绑定的房间不存在或不属于当前门店");
        }
        if (StrUtil.isBlank(room.getBeancommRoomUuid()) && StrUtil.isBlank(room.getBeancommRoomNo()) && StrUtil.isBlank(room.getNickNum())) {
            throw ServiceExceptionUtil.exception0(1_002_090_106, "当前房间未配置翼数房间UUID或翼数房号");
        }

        String rawMac = firstNotBlank(bind.getBeancommMac(), bind.getDeviceMac(), bind.getActiveDeviceMac());
        String beancommMac = normalizeBeancommMac(rawMac);
        if (StrUtil.isBlank(beancommMac)) {
            throw ServiceExceptionUtil.exception0(1_002_090_109, "当前设备未配置翼数设备MAC");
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
            throw ServiceExceptionUtil.exception0(1_002_090_104, "当前门店未绑定翼数酒店");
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
            throw ServiceExceptionUtil.exception0(1_002_090_109, "当前取电开关未配置翼数设备MAC");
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
                .eq(RoomDeviceBindDO::getBindRole, BIND_ROLE_POWER_SWITCH)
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
            throw ServiceExceptionUtil.exception0(1_002_090_114, "翼数控制动作不能为空");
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
        boolean typeOk = BEANCOMM_TYPE_PLUG_CARD.equals(type);
        boolean legacyRoleOk = StrUtil.isBlank(type) && BIND_ROLE_POWER_SWITCH.equals(role);
        if (!typeOk && !legacyRoleOk) {
            throw ServiceExceptionUtil.exception0(1_002_090_128, "现阶段透传只支持插卡取电设备");
        }
    }

    private String normalizePlugCardPassthroughCommand(String command) {
        String normalized = command == null ? null : command.trim().toLowerCase(Locale.ROOT);
        if (StrUtil.isBlank(normalized)) {
            // 兼容上一版“透传测试”按钮，未传 command 时默认按开门处理。
            return COMMAND_OPEN;
        }
        if (!COMMAND_OPEN.equals(normalized) && !COMMAND_CLOSE.equals(normalized)) {
            throw ServiceExceptionUtil.exception0(1_002_090_129, "插卡取电透传动作只支持 open/close");
        }
        return normalized;
    }

    /**
     * 插卡取电透传门锁开/关：默认生成 12 字节短帧，确保不超过翼数 passthrough buffer 最大 12 字节限制。
     *
     * 短帧格式（总长 12B / 24 HEX）：
     * A4(1B) + messageId(3B) + functionMode(1B) + validUtcLow(3B) + signPwd(3B) + crc(1B)
     *
     * 说明：
     * 1. functionMode 继续沿用现有开/关门语义：02=开门，04=关门；
     * 2. signPwd 继续复用现有 LockUtil2.secret(...)，签名源包含短帧 body、真实门锁 MAC、门店 code；
     * 3. 这个方法只决定真正下发给翼数的 payload.data；
     * 4. 原 20 字节完整 A4 逻辑保留在 resolvePlugCardPassthroughDataLegacyFullA4(...)，不会删除，便于回退/对比。
     */
    private DoorLockA4Command resolvePlugCardPassthroughData(DeviceControlContext ctx, String command) {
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

            result.commandHex = buildPlugCardA4Short12Command(storeCode, lockMac, messageId, validUtcTime, functionMode);
            result.lockMac = lockMac;
            result.messageId = messageId;
            result.baseId = baseId;
            result.functionMode = functionMode;
            result.validUtcTime = validUtcTime;
            result.validSeconds = validSeconds;
            result.protocolMode = PLUG_CARD_PASSTHROUGH_PROTOCOL_A4_SHORT_12;

            // 保留原完整 A4 生成结果，只作为日志/返回信息对比，不下发，避免超过翼数 12 字节限制。
            result.legacyFullA4Hex = buildPlugCardLegacyFullA4Command(storeCode, lockMac, messageId, validUtcTime, baseId, functionMode);
            result.legacyFullA4Bytes = countHexBytes(result.legacyFullA4Hex);

            int bytes = countHexBytes(result.commandHex);
            if (bytes > PLUG_CARD_PASSTHROUGH_MAX_BYTES) {
                throw new IllegalStateException("12字节短帧生成异常，实际长度=" + bytes + "字节，data=" + result.commandHex);
            }
            return result;
        } catch (Exception e) {
            log.error("[BeancommOpenService][resolvePlugCardPassthroughData][12字节短指令生成失败][storeId={}, roomId={}, bindId={}, command={}, storeCode={}, plugCardMac={}, lockMac={}, messageId={}, baseId={}, functionMode={}, validUtc={}]",
                    ctx.store.getId(), ctx.room.getId(), ctx.bind.getId(), command, storeCode, ctx.deviceMac, lockMac, messageId, baseId, functionMode, validUtcTime, e);
            throw ServiceExceptionUtil.exception0(1_002_090_123,
                    (COMMAND_CLOSE.equals(command) ? "插卡取电透传12字节关门指令生成失败：" : "插卡取电透传12字节开门指令生成失败：") + e.getMessage());
        }
    }

    /**
     * 原插卡取电透传完整 A4 逻辑：20 字节 / 40 HEX。
     * 按用户要求保留，不删除；当前不再作为默认 payload.data 下发，因为翼数文档限制 passthrough data 最大 12 字节。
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
                    (COMMAND_CLOSE.equals(command) ? "插卡取电透传完整A4关门指令生成失败：" : "插卡取电透传完整A4开门指令生成失败：") + e.getMessage());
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

    private String buildPlugCardA4Short12Command(String storeCode,
                                                String lockMac,
                                                String messageId,
                                                String validUtcTime,
                                                String functionMode) throws Exception {
        String header = "A4";
        String msg = LockUtil2.leftPadHex(messageId, 3, "12字节透传指令序号");
        String fun = LockUtil2.leftPadHex(functionMode, 1, "12字节透传功能模式");
        String utc = LockUtil2.leftPadHex(validUtcTime, 4, "12字节透传有效期UTC时间");
        // 12 字节短帧装不下完整 4B UTC，取低 3B。完整 validUtcTime 仍在日志/返回 payload 中保留，便于排查。
        String validUtcLow3Bytes = utc.substring(utc.length() - 6);
        String body = msg + fun + validUtcLow3Bytes;
        String pwd = LockUtil2.secret(header + body + lockMac + storeCode);
        byte crc = LockUtil2.calcCrc1(header, body + pwd);
        String commandHex = (header + body + pwd + String.format("%02X", crc & 0xFF)).toLowerCase(Locale.ROOT);
        int bytes = countHexBytes(commandHex);
        if (bytes != PLUG_CARD_PASSTHROUGH_MAX_BYTES) {
            throw new IllegalStateException("12字节透传指令长度错误，实际=" + bytes + "字节，data=" + commandHex);
        }
        return commandHex;
    }

    private int countHexBytes(String hex) {
        if (hex == null) {
            return 0;
        }
        return LockUtil2.cleanHex(hex).length() / 2;
    }

    private String resolveRoomDoorLockMacForPassthrough(DeviceControlContext ctx) {
        if (isDoorLockLikeBind(ctx.bind)) {
            return normalizeDoorLockMacOrThrow(firstNotBlank(ctx.bind.getDeviceMac(), ctx.bind.getActiveDeviceMac(), ctx.bind.getBeancommMac()), "当前绑定门锁MAC");
        }
        RoomDeviceBindDO masterLockBind = roomDeviceBindMapper.selectOne(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, ctx.store.getId())
                .eq(RoomDeviceBindDO::getRoomId, ctx.room.getId())
                .eq(RoomDeviceBindDO::getDeleted, false)
                .in(RoomDeviceBindDO::getBindRole, BIND_ROLE_MASTER_LOCK, BIND_ROLE_DOOR_LOCK_MODULE)
                .orderByDesc(RoomDeviceBindDO::getPrimaryFlag)
                .orderByAsc(RoomDeviceBindDO::getPositionNo)
                .last("LIMIT 1"));
        if (masterLockBind == null) {
            throw ServiceExceptionUtil.exception0(1_002_090_124, "当前房间未绑定门锁，无法自动生成A4开锁透传指令");
        }
        return normalizeDoorLockMacOrThrow(firstNotBlank(masterLockBind.getDeviceMac(), masterLockBind.getActiveDeviceMac(), masterLockBind.getBeancommMac()), "房间主门锁MAC");
    }

    private String normalizeDoorLockMacOrThrow(String rawMac, String fieldName) {
        try {
            return LockUtil2.normalizeDeviceMacHex(rawMac);
        } catch (Exception e) {
            throw ServiceExceptionUtil.exception0(1_002_090_124, fieldName + "为空或格式错误，无法动态生成A4指令：" + rawMac);
        }
    }

    private String normalizeDoorLockCommand(String command) {
        String normalized = command == null ? null : command.trim().toLowerCase(Locale.ROOT);
        if (!COMMAND_OPEN.equals(normalized) && !COMMAND_CLOSE.equals(normalized)) {
            throw ServiceExceptionUtil.exception0(1_002_090_118, "门锁透传动作只支持 open/close");
        }
        return normalized;
    }

    private DoorLockA4Command resolveDoorLockPassthroughData(DeviceControlContext ctx,
                                                               BeancommDoorLockPassthroughReqVO reqVO,
                                                               String command) {
        DoorLockA4Command result = new DoorLockA4Command();
        String fieldName = COMMAND_OPEN.equals(command) ? "门锁透传开门HEX" : "门锁透传关门HEX";

        // 兼容调试场景：如果请求显式传了 data，就直接使用请求 data；正常业务不再依赖配置，每次动态生成 A4。
        if (StrUtil.isNotBlank(reqVO.getData())) {
            result.commandHex = normalizePassthroughHex(reqVO.getData(), fieldName, -1);
            result.lockMac = resolveDoorLockMac(ctx, reqVO.getLockMac());
            result.messageId = "MANUAL";
            result.baseId = firstNotBlank(reqVO.getBaseId(), A4_DEFAULT_BASE_ID);
            result.functionMode = firstNotBlank(reqVO.getFunctionMode(), COMMAND_OPEN.equals(command) ? A4_OPEN_FUNCTION_MODE : A4_CLOSE_FUNCTION_MODE);
            result.validUtcTime = "MANUAL";
            result.validSeconds = reqVO.getValidSeconds() == null ? A4_DEFAULT_VALID_SECONDS : reqVO.getValidSeconds();
            return result;
        }

        String storeCode = null;
        String lockMac = null;
        String messageId = null;
        String baseId = null;
        String functionMode = null;
        try {
            storeCode = LockUtil2.normalizeStoreIdHex(ctx.store.getCode());
            lockMac = resolveDoorLockMac(ctx, reqVO.getLockMac());
            messageId = nextDoorLockMessageId(ctx.store.getId(), ctx.room.getId(), ctx.room);
            String buildNum = LockUtil2.leftPadHex(firstNotBlank(reqVO.getBuildNum(), A4_DEFAULT_BUILD_NUM), 1, "A4楼栋标识");
            String floorNum = LockUtil2.leftPadHex(firstNotBlank(reqVO.getFloorNum(), A4_DEFAULT_FLOOR_NUM), 2, "A4楼层标识");
            baseId = resolveA4BaseId(ctx.store, reqVO.getBaseId());
            functionMode = LockUtil2.leftPadHex(firstNotBlank(reqVO.getFunctionMode(), COMMAND_OPEN.equals(command) ? A4_OPEN_FUNCTION_MODE : A4_CLOSE_FUNCTION_MODE), 1, "A4功能模式");
            int validSeconds = reqVO.getValidSeconds() == null ? A4_DEFAULT_VALID_SECONDS : Math.max(0, reqVO.getValidSeconds());
            String validUtcTime = LockUtil2.getFutureUTCTime(validSeconds);

            result.commandHex = LockUtil2.cmdA4(storeCode, lockMac, messageId, validUtcTime, buildNum, floorNum, baseId, functionMode).toLowerCase(Locale.ROOT);
            result.lockMac = lockMac;
            result.messageId = messageId;
            result.baseId = baseId;
            result.functionMode = functionMode;
            result.validUtcTime = validUtcTime;
            result.validSeconds = validSeconds;
            return result;
        } catch (Exception e) {
            log.error("[BeancommOpenService][resolveDoorLockPassthroughData][A4指令生成失败][storeId={}, roomId={}, command={}, storeCode={}, lockMac={}, messageId={}, baseId={}, functionMode={}]",
                    ctx.store.getId(), ctx.room.getId(), command, storeCode, lockMac, messageId, baseId, functionMode, e);
            throw ServiceExceptionUtil.exception0(1_002_090_123, "门锁A4透传指令生成失败：" + e.getMessage());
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
        if (bind == null) {
            return false;
        }
        String role = StrUtil.blankToDefault(bind.getBindRole(), "").trim().toUpperCase(Locale.ROOT);
        if (BIND_ROLE_MASTER_LOCK.equals(role) || BIND_ROLE_DOOR_LOCK_MODULE.equals(role)) {
            return true;
        }
        String type = StrUtil.blankToDefault(bind.getBeancommDeviceType(), "").trim().toLowerCase(Locale.ROOT);
        if (type.contains("door_lock") || type.equals("lock") || type.contains("lock_module")) {
            return true;
        }
        String name = (firstNotBlank(bind.getProductName(), bind.getBeancommDeviceName(), "") + "").toLowerCase(Locale.ROOT);
        return name.contains("门锁") || name.contains("锁") || name.contains("lock");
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
        return respVO;
    }

    /** 请求翼数接口时使用的小写 MAC。 */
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
