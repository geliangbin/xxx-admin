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

    CommonResult<Object> createBuilding(CreateBuildingReqVO reqVO);

    CommonResult<Object> createFloor(CreateFloorReqVO reqVO);

    CommonResult<Object> createRoom(CreateRoomReqVO reqVO);

    CommonResult<Object> createRoomType(CreateRoomTypeReqVO reqVO);

    CommonResult<Object> deleteBuilding(DeleteBuildingReqVO reqVO);

    CommonResult<Object> deleteFloor(DeleteFloorReqVO reqVO);

    CommonResult<Object> deleteRoom(DeleteRoomReqVO reqVO);

    CommonResult<Object> deleteRoomType(DeleteRoomTypeReqVO reqVO);
}