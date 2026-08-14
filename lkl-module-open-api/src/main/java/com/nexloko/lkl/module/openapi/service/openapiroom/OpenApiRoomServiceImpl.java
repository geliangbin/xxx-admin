package com.nexloko.lkl.module.openapi.service.openapiroom;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.LiveOrderChangeRoomReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.LiveOrderContinueStayReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.LiveOrderGuestAddReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.LiveOrderSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomtype.RoomTypeDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.floor.FloorMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomtype.RoomTypeMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.service.liveorder.LiveOrderService;
import com.nexloko.lkl.module.hotel.service.room.RoomService;
import com.nexloko.lkl.module.openapi.controller.open.room.vo.*;
import com.nexloko.lkl.module.openapi.dal.dataobject.openapiapp.OpenApiAppDO;
import com.nexloko.lkl.module.openapi.enums.ErrorCodeConstants;
import com.nexloko.lkl.module.openapi.service.openapiapp.OpenApiAppService;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class OpenApiRoomServiceImpl implements OpenApiRoomService {

    @Resource
    private LiveOrderService liveOrderService;

    @Resource
    private RoomService roomService;

    @Resource
    private OpenApiAppService openApiAppService;

    @Resource
    private RoomMapper roomMapper;

    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;

    @Resource
    private DeviceMapper deviceMapper;

    @Resource
    private RoomTypeMapper roomTypeMapper;

    @Resource
    private BuildMapper buildMapper;

    @Resource
    private FloorMapper floorMapper;

    @Resource
    private StoreMapper storeMapper;

    @Override
    public CommonResult<Object> checkIn(CheckInReqVO reqVO) {
        if (StrUtil.isBlank(reqVO.getName())) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_ROOM_GUEST_NAME_EMPTY);
        }

        LiveOrderSaveReqVO saveReqVO = new LiveOrderSaveReqVO();
        saveReqVO.setStoreId(reqVO.getStoreId());
        saveReqVO.setRoomId(reqVO.getRoomId());
        saveReqVO.setLiveInAt(reqVO.getLiveInAt() != null ? reqVO.getLiveInAt() : LocalDateTime.now());
        saveReqVO.setLiveOutAt(reqVO.getLiveOutAt());
        saveReqVO.setStatus(1);

        Long orderId = liveOrderService.createLiveOrder(saveReqVO);

        Map<String, Object> result = new HashMap<>();
        result.put("orderId", orderId);
        result.put("storeId", reqVO.getStoreId());
        result.put("roomId", reqVO.getRoomId());
        result.put("guestName", reqVO.getName());
        result.put("liveInAt", reqVO.getLiveInAt());
        result.put("liveOutAt", reqVO.getLiveOutAt());

        return CommonResult.success(result);
    }

    @Override
    public CommonResult<Object> checkOut(CheckOutReqVO reqVO) {
        liveOrderService.checkOut(reqVO.getOrderId(), reqVO.getStoreId());

        Map<String, Object> result = new HashMap<>();
        result.put("orderId", reqVO.getOrderId());
        result.put("storeId", reqVO.getStoreId());
        result.put("checkOutTime", LocalDateTime.now());

        return CommonResult.success(result);
    }

    @Override
    public CommonResult<Object> changeRoom(ChangeRoomReqVO reqVO) {
        LiveOrderChangeRoomReqVO changeReqVO = new LiveOrderChangeRoomReqVO();
        changeReqVO.setOldOrderId(reqVO.getOrderId());
        changeReqVO.setNewRoomId(reqVO.getNewRoomId());
        changeReqVO.setStoreId(reqVO.getStoreId());

        Long newOrderId = liveOrderService.changeRoom(changeReqVO);

        Map<String, Object> result = new HashMap<>();
        result.put("orderId", newOrderId);
        result.put("oldRoomId", reqVO.getOldRoomId());
        result.put("newRoomId", reqVO.getNewRoomId());

        return CommonResult.success(result);
    }

    @Override
    public CommonResult<Object> extendStay(ExtendStayReqVO reqVO) {
        LiveOrderContinueStayReqVO stayReqVO = new LiveOrderContinueStayReqVO();
        stayReqVO.setOrderId(reqVO.getOrderId());
        stayReqVO.setExtendStayTime(reqVO.getNewLiveOutAt());
        stayReqVO.setStoreId(reqVO.getStoreId());
        stayReqVO.setRoomId(reqVO.getRoomId());

        liveOrderService.continueStay(stayReqVO);

        Map<String, Object> result = new HashMap<>();
        result.put("orderId", reqVO.getOrderId());
        result.put("newLiveOutAt", reqVO.getNewLiveOutAt());

        return CommonResult.success(result);
    }

    @Override
    public CommonResult<Object> addGuest(AddGuestReqVO reqVO) {
        LiveOrderGuestAddReqVO guestReqVO = new LiveOrderGuestAddReqVO();
        guestReqVO.setOrderId(reqVO.getOrderId());
        guestReqVO.setName(reqVO.getName());
        guestReqVO.setPhone(reqVO.getPhone());
        guestReqVO.setStoreId(reqVO.getStoreId());

        liveOrderService.addGuest(guestReqVO);

        Map<String, Object> result = new HashMap<>();
        result.put("orderId", reqVO.getOrderId());
        result.put("guestName", reqVO.getName());

        return CommonResult.success(result);
    }

    @Override
    public CommonResult<Object> bindDevice(BindDeviceReqVO reqVO) {
        Map<String, Object> result = new HashMap<>();
        result.put("storeId", reqVO.getStoreId());
        result.put("roomId", reqVO.getRoomId());
        result.put("deviceMac", reqVO.getDeviceMac());

        return CommonResult.success(result);
    }

    @Override
    public CommonResult<Object> getHotel(String appId) {
        OpenApiAppDO app = openApiAppService.getAppByAppId(appId);
        if (app == null) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_APP_NOT_EXISTS);
        }
        StoreDO storeDO = storeMapper.selectById(app.getStoreId());

        Map<String, Object> result = new HashMap<>();
        result.put("storeId", app.getStoreId());
        result.put("storeName", storeDO != null ? storeDO.getName() : "");

        return CommonResult.success(result);
    }

    @Override
    public PageResult<RoomListRespVO> getRoomPage(RoomListReqVO reqVO) {
        // 使用 MyBatis-Plus 分页查询
        Page<RoomDO> page = new Page<>(reqVO.getPageNo(), reqVO.getPageSize());
        LambdaQueryWrapper<RoomDO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(RoomDO::getStoreId, reqVO.getStoreId());

        Page<RoomDO> pageResult = roomMapper.selectPage(page, queryWrapper);

        List<RoomListRespVO> respList = pageResult.getRecords().stream().map(room -> {
            RoomListRespVO resp = new RoomListRespVO();
            resp.setRoomId(room.getId());
            resp.setRoomNo(StrUtil.isNotBlank(room.getNickNum()) ? room.getNickNum() : room.getNum());
            resp.setRoomTypeId(room.getTypeId());

            if (room.getTypeId() != null) {
                RoomTypeDO roomType = roomTypeMapper.selectById(room.getTypeId());
                if (roomType != null) {
                    resp.setRoomTypeName(roomType.getName());
                }
            }

            return resp;
        }).collect(Collectors.toList());

        PageResult<RoomListRespVO> result = new PageResult<>();
        result.setList(respList);
        result.setTotal(pageResult.getTotal());
        return result;
    }

    @Override
    public CommonResult<Object> getRoomInfo(RoomInfoReqVO reqVO) {
        RoomDO room = roomMapper.selectByIdAndStoreId(reqVO.getRoomId(), reqVO.getStoreId());
        if (room == null) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_ROOM_NOT_EXISTS);
        }

        List<RoomDeviceBindDO> binds = roomDeviceBindMapper.selectActiveListByRoomId(
                reqVO.getStoreId(), reqVO.getRoomId());

        List<RoomInfoRespVO.LockDevice> lockDevices = binds.stream()
                .filter(bind -> bind.getDeviceType() != null && bind.getDeviceType() == 1)
                .map(bind -> {
                    RoomInfoRespVO.LockDevice device = new RoomInfoRespVO.LockDevice();
                    device.setDeviceId(bind.getDeviceId());
                    device.setDeviceMac(bind.getDeviceMac());
                    device.setDeviceType(bind.getDeviceType());
                    return device;
                }).collect(Collectors.toList());

        RoomInfoRespVO resp = new RoomInfoRespVO();
        resp.setRoomId(room.getId());
        resp.setRoomName(StrUtil.isNotBlank(room.getNickNum()) ? room.getNickNum() : room.getName());
        resp.setLockDevices(lockDevices);

        return CommonResult.success(resp);
    }

}