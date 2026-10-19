package com.nexloko.lkl.module.hotel.controller.app.device;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.GatewayStoreBindReqVO;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.GatewayStoreRespVO;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.GatewayStoreUnbindReqVO;
import com.nexloko.lkl.module.hotel.service.roomdevicebind.RoomDeviceBindService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "APP端 - 网关门店绑定")
@RestController
@RequestMapping("/hotel/device/more")
@Validated
@Slf4j
public class AppGatewayStoreController {

    @Resource
    private RoomDeviceBindService roomDeviceBindService;

    @PostMapping("/bind")
    @Operation(summary = "网关绑定门店")
    public CommonResult<Boolean> bindGatewayToStore(@Valid @RequestBody GatewayStoreBindReqVO reqVO) {
        roomDeviceBindService.bindGatewayToStore(
                reqVO.getStoreId(),
                reqVO.getDeviceId(),
                reqVO.getDeviceMac(),
                reqVO.getSubType(),
                reqVO.getPosition());
        return success(true);
    }

    @PostMapping("/unbind")
    @Operation(summary = "网关解绑门店")
    public CommonResult<Boolean> unbindGatewayFromStore(@Valid @RequestBody GatewayStoreUnbindReqVO reqVO) {
        roomDeviceBindService.unbindGatewayFromStore(reqVO.getBindId());
        return success(true);
    }

    @PostMapping("/list")
    @Operation(summary = "查询门店网关列表")
    public CommonResult<List<GatewayStoreRespVO>> getStoreGatewayList(
            @RequestBody java.util.Map<String, Object> params) {
        Long storeId = params.get("storeId") != null ? Long.valueOf(params.get("storeId").toString()) : null;
        String subType = params.get("subType") != null ? params.get("subType").toString() : null;
        return success(roomDeviceBindService.getStoreGatewayList(storeId, subType));
    }
}