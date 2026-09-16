package com.nexloko.lkl.module.openapi.controller.open.room;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.openapi.controller.open.room.vo.*;
import com.nexloko.lkl.module.openapi.framework.permission.annotation.ApiLevel;
import com.nexloko.lkl.module.openapi.framework.signature.annotation.OpenApiSignature;
import com.nexloko.lkl.module.openapi.service.openapiroom.OpenApiRoomService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.annotation.security.PermitAll;
import javax.validation.Valid;

@Tag(name = "第三方API - 房态管理")
@RestController
@RequestMapping("/open-api/v1")
@PermitAll
@Validated
public class OpenApiRoomController {

    @Resource
    private OpenApiRoomService roomService;

    @PostMapping("/room/checkin")
    @Operation(summary = "办理入住")
    @OpenApiSignature
    @ApiLevel("basic")
    public CommonResult<Object> checkIn(@RequestBody @Valid CheckInReqVO reqVO) {
        return roomService.checkIn(reqVO);
    }

    @PostMapping("/room/checkout")
    @Operation(summary = "退房")
    @OpenApiSignature
    @ApiLevel("basic")
    public CommonResult<Object> checkOut(@RequestBody @Valid CheckOutReqVO reqVO) {
        return roomService.checkOut(reqVO);
    }

    @PostMapping("/room/change")
    @Operation(summary = "换房")
    @OpenApiSignature
    @ApiLevel("basic")
    public CommonResult<Object> changeRoom(@RequestBody @Valid ChangeRoomReqVO reqVO) {
        return roomService.changeRoom(reqVO);
    }

    @PostMapping("/room/extend")
    @Operation(summary = "续房")
    @OpenApiSignature
    @ApiLevel("basic")
    public CommonResult<Object> extendStay(@RequestBody @Valid ExtendStayReqVO reqVO) {
        return roomService.extendStay(reqVO);
    }

    @PostMapping("/room/add-guest")
    @Operation(summary = "新增同住人")
    @OpenApiSignature
    @ApiLevel("basic")
    public CommonResult<Object> addGuest(@RequestBody @Valid AddGuestReqVO reqVO) {
        return roomService.addGuest(reqVO);
    }

    @PostMapping("/room/bind")
    @Operation(summary = "房间绑定门锁")
    @OpenApiSignature
    @ApiLevel("premium")
    public CommonResult<Object> bindDevice(@RequestBody @Valid BindDeviceReqVO reqVO) {
        return roomService.bindDevice(reqVO);
    }

    @PostMapping("/room/unbind")
    @Operation(summary = "房间解绑门锁")
    @OpenApiSignature
    @ApiLevel("premium")
    public CommonResult<Object> unbindDevice(@RequestBody @Valid UnbindDeviceReqVO reqVO) {
        return roomService.unbindDevice(reqVO);
    }


    @GetMapping("/hotel")
    @Operation(summary = "根据appId获取门店信息")
    @OpenApiSignature
    @ApiLevel("basic")
    public CommonResult<Object> getHotel(@RequestHeader("appId") String appId) {
        return roomService.getHotel(appId);
    }

    @GetMapping("/room/list")
    @Operation(summary = "获取房间列表")
    @OpenApiSignature
    @ApiLevel("basic")
    public CommonResult<PageResult<RoomListRespVO>> getRoomPage(@ModelAttribute @Valid RoomListReqVO reqVO) {
        return CommonResult.success(roomService.getRoomPage(reqVO));
    }

    @GetMapping("/room/info")
    @Operation(summary = "获取房间信息")
    @OpenApiSignature
    @ApiLevel("basic")
    public CommonResult<Object> getRoomInfo(@ModelAttribute @Valid RoomInfoReqVO reqVO) {
        return roomService.getRoomInfo(reqVO);
    }

    @PostMapping("/building/create")
    @Operation(summary = "创建楼栋")
    @OpenApiSignature
    @ApiLevel("premium")
    public CommonResult<Object> createBuilding(@RequestBody @Valid CreateBuildingReqVO reqVO) {
        return roomService.createBuilding(reqVO);
    }

    @PostMapping("/floor/create")
    @Operation(summary = "创建楼层")
    @OpenApiSignature
    @ApiLevel("premium")
    public CommonResult<Object> createFloor(@RequestBody @Valid CreateFloorReqVO reqVO) {
        return roomService.createFloor(reqVO);
    }

    @PostMapping("/room/create")
    @Operation(summary = "创建房间")
    @OpenApiSignature
    @ApiLevel("premium")
    public CommonResult<Object> createRoom(@RequestBody @Valid CreateRoomReqVO reqVO) {
        return roomService.createRoom(reqVO);
    }

    @PostMapping("/room-type/create")
    @Operation(summary = "创建房型")
    @OpenApiSignature
    @ApiLevel("premium")
    public CommonResult<Object> createRoomType(@RequestBody @Valid CreateRoomTypeReqVO reqVO) {
        return roomService.createRoomType(reqVO);
    }

    @PostMapping("/building/delete")
    @Operation(summary = "删除楼栋")
    @OpenApiSignature
    @ApiLevel("premium")
    public CommonResult<Object> deleteBuilding(@RequestBody @Valid DeleteBuildingReqVO reqVO) {
        roomService.deleteBuilding(reqVO);
        return CommonResult.success(reqVO.getBuildingId());
    }

    @PostMapping("/floor/delete")
    @Operation(summary = "删除楼层")
    @OpenApiSignature
    @ApiLevel("premium")
    public CommonResult<Object> deleteFloor(@RequestBody @Valid DeleteFloorReqVO reqVO) {
        roomService.deleteFloor(reqVO);
        return CommonResult.success(reqVO.getFloorId());
    }

    @PostMapping("/room/delete")
    @Operation(summary = "删除房间")
    @OpenApiSignature
    @ApiLevel("premium")
    public CommonResult<Object> deleteRoom(@RequestBody @Valid DeleteRoomReqVO reqVO) {
        roomService.deleteRoom(reqVO);
        return CommonResult.success(reqVO.getRoomId());
    }

    @PostMapping("/room-type/delete")
    @Operation(summary = "删除房型")
    @OpenApiSignature
    @ApiLevel("premium")
    public CommonResult<Object> deleteRoomType(@RequestBody @Valid DeleteRoomTypeReqVO reqVO) {
        roomService.deleteRoomType(reqVO);
        return CommonResult.success(reqVO.getRoomTypeId());
    }
}