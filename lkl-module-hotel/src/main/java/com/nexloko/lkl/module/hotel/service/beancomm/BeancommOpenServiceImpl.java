package com.nexloko.lkl.module.hotel.service.beancomm;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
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
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 翼数开放平台业务服务。
 */
@Slf4j
@Service
@Validated
public class BeancommOpenServiceImpl implements BeancommOpenService {

    private static final String BEANCOMM_TYPE_PLUG_CARD = "plug_card";
    private static final String ACTION_TURN_ON = "turn_on";
    private static final String ACTION_TURN_OFF = "turn_off";
    private static final String BIND_ROLE_POWER_SWITCH = "POWER_SWITCH";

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
    public BeancommRemoteControlRespVO controlPlugCard(BeancommPlugCardControlReqVO reqVO) {
        RemoteControlContext ctx = buildAndCheckContext(reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getOrderId(), reqVO.getPositionNo());
        String action = Boolean.TRUE.equals(reqVO.getOn()) ? ACTION_TURN_ON : ACTION_TURN_OFF;

        BeancommRoomControlReqDTO request = new BeancommRoomControlReqDTO();
        fillRoomLocate(request, ctx);
        request.setAction(action);
        request.setMac(ctx.deviceMac);
        request.setPayload(Collections.emptyMap());

        log.info("[BeancommOpenService][controlPlugCard][下发前][storeId={}, roomId={}, orderId={}, hotelId={}, roomUuid={}, roomNo={}, positionNo={}, mac={}, action={}]",
                reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getOrderId(), ctx.store.getBeancommHotelId(), ctx.room.getBeancommRoomUuid(),
                StrUtil.blankToDefault(ctx.room.getBeancommRoomNo(), ctx.room.getNickNum()), reqVO.getPositionNo(), ctx.deviceMac, action);
        beancommOpenClient.post("/room/control", request, Object.class);
        log.info("[BeancommOpenService][controlPlugCard][下发成功][storeId={}, roomId={}, mac={}, action={}]",
                reqVO.getStoreId(), reqVO.getRoomId(), ctx.deviceMac, action);

        BeancommRemoteControlRespVO respVO = buildBaseResp(ctx);
        respVO.setSuccess(true);
        respVO.setAction(action);
        respVO.setMessage(Boolean.TRUE.equals(reqVO.getOn()) ? "远程通电指令已下发" : "远程断电指令已下发");

        try {
            BeancommRemoteControlRespVO latest = getPlugCardStatus(reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getOrderId(), reqVO.getPositionNo());
            respVO.setStatus(latest.getStatus());
        } catch (Exception e) {
            log.warn("[controlPlugCard][控制成功，但查询最新状态失败 storeId={} roomId={} orderId={}]",
                    reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getOrderId(), e);
        }
        return respVO;
    }

    @Override
    public BeancommRemoteControlRespVO getPlugCardStatus(Long storeId, Long roomId, Long orderId, Integer positionNo) {
        RemoteControlContext ctx = buildAndCheckContext(storeId, roomId, orderId, positionNo);

        BeancommRoomLocateReqDTO request = new BeancommRoomLocateReqDTO();
        fillRoomLocate(request, ctx);

        log.info("[BeancommOpenService][getPlugCardStatus][查询状态][storeId={}, roomId={}, orderId={}, hotelId={}, roomUuid={}, roomNo={}, mac={}]",
                storeId, roomId, orderId, ctx.store.getBeancommHotelId(), ctx.room.getBeancommRoomUuid(),
                StrUtil.blankToDefault(ctx.room.getBeancommRoomNo(), ctx.room.getNickNum()), ctx.deviceMac);
        BeancommOpenResponse<Object> openResp = beancommOpenClient.post("/room/status", request, Object.class);
        List<BeancommRoomStatusDTO> statusList = JsonUtils.convertObject(openResp.getData(), new TypeReference<List<BeancommRoomStatusDTO>>() {});

        BeancommRoomStatusDTO target = null;
        if (CollUtil.isNotEmpty(statusList)) {
            for (BeancommRoomStatusDTO statusDTO : statusList) {
                if (statusDTO == null) {
                    continue;
                }
                boolean typeMatch = BEANCOMM_TYPE_PLUG_CARD.equalsIgnoreCase(statusDTO.getType());
                boolean macMatch = StrUtil.equalsIgnoreCase(normalizeMac(ctx.deviceMac), normalizeMac(statusDTO.getMac()));
                if (typeMatch && macMatch) {
                    target = statusDTO;
                    break;
                }
            }
        }

        BeancommRemoteControlRespVO respVO = buildBaseResp(ctx);
        respVO.setSuccess(true);
        respVO.setAction("status");
        if (target == null) {
            respVO.setMessage("未查询到插卡取电设备状态，请确认翼数房间设备同步关系");
        } else {
            respVO.setMessage("查询成功");
            respVO.setStatus(target.getStatus());
        }
        return respVO;
    }

    private RemoteControlContext buildAndCheckContext(Long storeId, Long roomId, Long orderId, Integer positionNo) {
        if (storeId == null) {
            throw ServiceExceptionUtil.exception0(1_002_090_101, "门店ID不能为空");
        }
        if (roomId == null) {
            throw ServiceExceptionUtil.exception0(1_002_090_102, "房间ID不能为空");
        }

        StoreDO store = storeMapper.selectByIdAndDeletedFalse(storeId);
        if (store == null) {
            throw ServiceExceptionUtil.exception0(1_002_090_103, "门店不存在或已删除");
        }
        if (store.getBeancommHotelId() == null) {
            throw ServiceExceptionUtil.exception0(1_002_090_104, "当前门店未配置翼数酒店ID，请先完成 h_store.beancomm_hotel_id 映射");
        }

        RoomDO room = roomMapper.selectByIdAndStoreIdCard(roomId, storeId);
        if (room == null) {
            throw ServiceExceptionUtil.exception0(1_002_090_105, "房间不存在或不属于当前门店");
        }
        if (StrUtil.isBlank(room.getBeancommRoomUuid()) && StrUtil.isBlank(room.getBeancommRoomNo()) && StrUtil.isBlank(room.getNickNum())) {
            throw ServiceExceptionUtil.exception0(1_002_090_106, "当前房间未配置翼数房间UUID或翼数房号");
        }

        if (orderId != null) {
            LiveOrderDO order = liveOrderMapper.selectOne(new LambdaQueryWrapper<LiveOrderDO>()
                    .eq(LiveOrderDO::getId, orderId)
                    .eq(LiveOrderDO::getStoreId, storeId)
                    .eq(LiveOrderDO::getRoomId, roomId)
                    .eq(LiveOrderDO::getDeleted, false)
                    .last("LIMIT 1"));
            if (order == null) {
                throw ServiceExceptionUtil.exception0(1_002_090_107, "入住单不存在，或订单不属于当前门店/房间");
            }
        }

        RoomDeviceBindDO powerBind = selectPowerSwitchBind(storeId, roomId, positionNo);
        if (powerBind == null) {
            throw ServiceExceptionUtil.exception0(1_002_090_108, "当前房间未绑定取电开关设备");
        }

        String deviceMac = StrUtil.blankToDefault(powerBind.getBeancommMac(), powerBind.getDeviceMac());
        if (StrUtil.isBlank(deviceMac)) {
            throw ServiceExceptionUtil.exception0(1_002_090_109, "当前取电开关未配置翼数设备MAC");
        }

        log.info("[BeancommOpenService][buildAndCheckContext][通过][storeId={}, roomId={}, orderId={}, positionNo={}, hotelId={}, roomUuid={}, roomNo={}, bindId={}, mac={}]",
                storeId, roomId, orderId, positionNo, store.getBeancommHotelId(), room.getBeancommRoomUuid(),
                StrUtil.blankToDefault(room.getBeancommRoomNo(), room.getNickNum()), powerBind.getId(), normalizeMac(deviceMac));

        RemoteControlContext ctx = new RemoteControlContext();
        ctx.store = store;
        ctx.room = room;
        ctx.orderId = orderId;
        ctx.powerBind = powerBind;
        ctx.deviceMac = normalizeMac(deviceMac);
        return ctx;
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

    private void fillRoomLocate(BeancommRoomLocateReqDTO reqDTO, RemoteControlContext ctx) {
        reqDTO.setRoomUuid(ctx.room.getBeancommRoomUuid());
        reqDTO.setHotelId(ctx.store.getBeancommHotelId());
        reqDTO.setRoomNo(StrUtil.blankToDefault(ctx.room.getBeancommRoomNo(), ctx.room.getNickNum()));
    }

    private void fillRoomLocate(BeancommRoomControlReqDTO reqDTO, RemoteControlContext ctx) {
        reqDTO.setRoomUuid(ctx.room.getBeancommRoomUuid());
        reqDTO.setHotelId(ctx.store.getBeancommHotelId());
        reqDTO.setRoomNo(StrUtil.blankToDefault(ctx.room.getBeancommRoomNo(), ctx.room.getNickNum()));
    }

    private BeancommRemoteControlRespVO buildBaseResp(RemoteControlContext ctx) {
        BeancommRemoteControlRespVO respVO = new BeancommRemoteControlRespVO();
        respVO.setSuccess(false);
        respVO.setStoreId(ctx.store.getId());
        respVO.setRoomId(ctx.room.getId());
        respVO.setOrderId(ctx.orderId);
        respVO.setBeancommHotelId(ctx.store.getBeancommHotelId());
        respVO.setBeancommRoomUuid(ctx.room.getBeancommRoomUuid());
        respVO.setBeancommRoomNo(StrUtil.blankToDefault(ctx.room.getBeancommRoomNo(), ctx.room.getNickNum()));
        respVO.setDeviceMac(ctx.deviceMac);
        return respVO;
    }

    private String normalizeMac(String mac) {
        if (mac == null) {
            return null;
        }
        return mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }

    private static class RemoteControlContext {
        private StoreDO store;
        private RoomDO room;
        private Long orderId;
        private RoomDeviceBindDO powerBind;
        private String deviceMac;
    }
}
