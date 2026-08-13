package com.nexloko.lkl.module.openapi.controller.open.room;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.openapi.controller.open.room.vo.*;
import com.nexloko.lkl.module.openapi.framework.permission.annotation.ApiLevel;
import com.nexloko.lkl.module.openapi.framework.signature.annotation.OpenApiSignature;
import com.nexloko.lkl.module.openapi.service.openapiroom.OpenApiRoomService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;

@Tag(name = "第三方API - 房态管理")
@RestController
@RequestMapping("/open-api/v1/room")
@Validated
public class OpenApiRoomController {

    @Resource
    private OpenApiRoomService roomService;

    @PostMapping("/check-in")
    @Operation(summary = "办理入住")
    @OpenApiSignature
    @ApiLevel("basic")
    public CommonResult<Object> checkIn(@RequestBody @Valid CheckInReqVO reqVO) {
        return roomService.checkIn(reqVO);
    }

    @PostMapping("/check-out")
    @Operation(summary = "退房")
    @OpenApiSignature
    @ApiLevel("basic")
    public CommonResult<Object> checkOut(@RequestBody @Valid CheckOutReqVO reqVO) {
        return roomService.checkOut(reqVO);
    }

    @PostMapping("/change-room")
    @Operation(summary = "换房")
    @OpenApiSignature
    @ApiLevel("basic")
    public CommonResult<Object> changeRoom(@RequestBody @Valid ChangeRoomReqVO reqVO) {
        return roomService.changeRoom(reqVO);
    }

    @PostMapping("/extend-stay")
    @Operation(summary = "续房")
    @OpenApiSignature
    @ApiLevel("basic")
    public CommonResult<Object> extendStay(@RequestBody @Valid ExtendStayReqVO reqVO) {
        return roomService.extendStay(reqVO);
    }

    @PostMapping("/add-guest")
    @Operation(summary = "新增同住人")
    @OpenApiSignature
    @ApiLevel("basic")
    public CommonResult<Object> addGuest(@RequestBody @Valid AddGuestReqVO reqVO) {
        return roomService.addGuest(reqVO);
    }

    @PostMapping("/bind-device")
    @Operation(summary = "房间绑定门锁")
    @OpenApiSignature
    @ApiLevel("premium")
    public CommonResult<Object> bindDevice(@RequestBody @Valid BindDeviceReqVO reqVO) {
        return roomService.bindDevice(reqVO);
    }

}