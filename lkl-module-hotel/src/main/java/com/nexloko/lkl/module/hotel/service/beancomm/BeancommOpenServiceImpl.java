package com.nexloko.lkl.module.hotel.service.beancomm;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.config.BeancommOpenProperties;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommDeviceControlReqVO;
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
    private static final String COMMAND_OPEN = "open";
    private static final String COMMAND_CLOSE = "close";
    private static final int PASSTHROUGH_MAX_HEX_LENGTH = 24;

    private static final Set<String> READ_ONLY_TYPES = new HashSet<>(Arrays.asList(
            "gateway", "door_sensor", "human_sensor", "sensor", "body_sensor"
    ));

    private static final Set<String> SUPPORTED_ACTIONS = new HashSet<>(Arrays.asList(
            "execute_scene",
            "turn_on", "turn_off", "trun_off", ACTION_PASSTHROUGH,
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
    private BeancommOpenProperties beancommOpenProperties;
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

        log.info("[BeancommOpenService][controlDevice][下发前][storeId={}, roomId={}, bindId={}, orderId={}, hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}, action={}, payload={}]",
                reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), reqVO.getOrderId(), ctx.store.getBeancommHotelId(),
                ctx.room.getBeancommRoomUuid(), getRoomNoForSend(ctx.room), ctx.bind.getBeancommDeviceType(), ctx.deviceMac, action, JsonUtils.toJsonString(payload));
        beancommOpenClient.post("/room/control", request, Object.class);
        log.info("[BeancommOpenService][controlDevice][下发成功][storeId={}, roomId={}, bindId={}, type={}, mac={}, action={}]",
                reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), ctx.bind.getBeancommDeviceType(), ctx.deviceMac, action);

        BeancommRemoteControlRespVO respVO = buildBaseResp(ctx);
        respVO.setSuccess(true);
        respVO.setAction(action);
        respVO.setPayload(payload);
        respVO.setMessage("翼数设备控制指令已下发");
        try {
            BeancommRemoteControlRespVO latest = getDeviceStatus(reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), reqVO.getOrderId());
            respVO.setStatus(latest.getStatus());
        } catch (Exception e) {
            log.warn("[BeancommOpenService][controlDevice][控制成功，但查询最新状态失败][storeId={}, roomId={}, bindId={}]",
                    reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), e);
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
        String data = resolveDoorLockPassthroughData(command, reqVO.getData());

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("data", data);

        BeancommRoomControlReqDTO request = new BeancommRoomControlReqDTO();
        fillRoomLocate(request, ctx);
        request.setAction(ACTION_PASSTHROUGH);
        request.setMac(ctx.deviceMac);
        request.setPayload(payload);

        log.info("[BeancommOpenService][controlDoorLockPassthrough][下发前][storeId={}, roomId={}, bindId={}, orderId={}, command={}, hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}, data={}]",
                reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), reqVO.getOrderId(), command, ctx.store.getBeancommHotelId(),
                ctx.room.getBeancommRoomUuid(), getRoomNoForSend(ctx.room), ctx.bind.getBeancommDeviceType(), ctx.deviceMac, data);
        beancommOpenClient.post("/room/control", request, Object.class);
        log.info("[BeancommOpenService][controlDoorLockPassthrough][下发成功][storeId={}, roomId={}, bindId={}, command={}, mac={}, data={}]",
                reqVO.getStoreId(), ctx.room.getId(), ctx.bind.getId(), command, ctx.deviceMac, data);

        BeancommRemoteControlRespVO respVO = buildBaseResp(ctx);
        respVO.setSuccess(true);
        respVO.setAction(ACTION_PASSTHROUGH);
        respVO.setPayload(payload);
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

    private String normalizeDoorLockCommand(String command) {
        String normalized = command == null ? null : command.trim().toLowerCase(Locale.ROOT);
        if (!COMMAND_OPEN.equals(normalized) && !COMMAND_CLOSE.equals(normalized)) {
            throw ServiceExceptionUtil.exception0(1_002_090_118, "门锁透传动作只支持 open/close");
        }
        return normalized;
    }

    private String resolveDoorLockPassthroughData(String command, String requestData) {
        String configuredData = COMMAND_OPEN.equals(command)
                ? beancommOpenProperties.getDoorLockOpenPayload()
                : beancommOpenProperties.getDoorLockClosePayload();
        String rawData = firstNotBlank(requestData, configuredData);
        String fieldName = COMMAND_OPEN.equals(command) ? "门锁透传开门HEX" : "门锁透传关门HEX";
        return normalizePassthroughHex(rawData, fieldName);
    }

    private String normalizePassthroughHex(String hex, String fieldName) {
        String text = hex == null ? null : hex.trim()
                .replace(" ", "")
                .replace(":", "")
                .replace("-", "")
                .replace("0x", "")
                .replace("0X", "");
        if (StrUtil.isBlank(text)) {
            throw ServiceExceptionUtil.exception0(1_002_090_119, fieldName + "不能为空，请在请求 data 中传入，或配置 hotel.beancomm.open.door-lock-open-payload / door-lock-close-payload");
        }
        if ((text.length() & 1) == 1) {
            throw ServiceExceptionUtil.exception0(1_002_090_120, fieldName + "必须是偶数位 HEX");
        }
        if (text.length() > PASSTHROUGH_MAX_HEX_LENGTH) {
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

    private static class DeviceControlContext {
        private StoreDO store;
        private RoomDO room;
        private Long orderId;
        private RoomDeviceBindDO bind;
        private String deviceMac;
    }
}
