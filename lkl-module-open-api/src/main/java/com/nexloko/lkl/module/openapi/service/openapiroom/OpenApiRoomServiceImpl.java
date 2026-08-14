package com.nexloko.lkl.module.openapi.service.openapiroom;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.*;
import com.nexloko.lkl.module.hotel.service.liveorder.LiveOrderService;
import com.nexloko.lkl.module.hotel.service.room.RoomService;
import com.nexloko.lkl.module.openapi.controller.open.room.vo.*;
import com.nexloko.lkl.module.openapi.enums.ErrorCodeConstants;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Service
public class OpenApiRoomServiceImpl implements OpenApiRoomService {

    @Resource
    private LiveOrderService liveOrderService;

    @Resource
    private RoomService roomService;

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
        // 房间绑定设备逻辑，这里返回基础信息
        // 实际绑定逻辑需要根据业务需求实现
        Map<String, Object> result = new HashMap<>();
        result.put("storeId", reqVO.getStoreId());
        result.put("roomId", reqVO.getRoomId());
        result.put("deviceMac", reqVO.getDeviceMac());

        return CommonResult.success(result);
    }

}