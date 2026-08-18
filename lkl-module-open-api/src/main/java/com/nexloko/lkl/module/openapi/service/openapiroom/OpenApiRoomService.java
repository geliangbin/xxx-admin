package com.nexloko.lkl.module.openapi.service.openapiroom;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.openapi.controller.open.room.vo.*;

public interface OpenApiRoomService {

    CommonResult<Object> checkIn(CheckInReqVO reqVO);

    CommonResult<Object> checkOut(CheckOutReqVO reqVO);

    CommonResult<Object> changeRoom(ChangeRoomReqVO reqVO);

    CommonResult<Object> extendStay(ExtendStayReqVO reqVO);

    CommonResult<Object> addGuest(AddGuestReqVO reqVO);

    CommonResult<Object> bindDevice(BindDeviceReqVO reqVO);

    CommonResult<Object> unbindDevice(UnbindDeviceReqVO reqVO);

    CommonResult<Object> getHotel(String appId);

    PageResult<RoomListRespVO> getRoomPage(RoomListReqVO reqVO);

    CommonResult<Object> getRoomInfo(RoomInfoReqVO reqVO);

}