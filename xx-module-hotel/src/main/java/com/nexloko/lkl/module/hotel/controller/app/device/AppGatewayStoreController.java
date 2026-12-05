package com.nexloko.lkl.module.hotel.controller.app.device;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDevicePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDeviceRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.GatewayPhysicalBindReqVO;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.GatewayStoreBindReqVO;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.GatewayStoreListReqVO;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.GatewayStoreRespVO;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.GatewayStoreUnbindReqVO;
import com.nexloko.lkl.module.hotel.service.iot.business.GatewayPhysicalBindingService;
import com.nexloko.lkl.module.hotel.service.iot.manage.IotDeviceManagementService;
import com.nexloko.lkl.module.hotel.service.roomdevicebind.RoomDeviceBindService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import com.nexloko.lkl.module.hotel.service.iot.manage.IotDeviceManagementService;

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

    @Resource
    private GatewayPhysicalBindingService physicalBindingService;

    @Resource
    private IotDeviceManagementService iotDeviceManagementService;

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
    public CommonResult<List<GatewayStoreRespVO>> getStoreGatewayList(@Valid @RequestBody GatewayStoreListReqVO reqVO) {
        return success(roomDeviceBindService.getStoreGatewayList(reqVO.getStoreId(), reqVO.getSubType()));
    }

    /**
     * 一对多网关绑定子设备
     */
    @PostMapping("/physical-bind")
    @Operation(summary = "正式MQTT：网关绑定门锁F0/04（异步确认）")
    public CommonResult<List<GatewayPhysicalBindingService.Submission>> physicalBind(
            @Valid @RequestBody GatewayPhysicalBindReqVO req) {
        return success(physicalBindingService.bind(req.getGatewayDeviceId(), req.getChildDeviceIds()));
    }

    /**
     * 一对多网关 解绑子设备
     * 
     * @param req
     * @return
     */
    @PostMapping("/physical-unbind")
    @Operation(summary = "正式MQTT：网关解绑门锁F0/04（异步确认）")
    public CommonResult<List<GatewayPhysicalBindingService.Submission>> physicalUnbind(
            @Valid @RequestBody GatewayPhysicalBindReqVO req) {
        return success(physicalBindingService.unbind(req.getGatewayDeviceId(), req.getChildDeviceIds()));
    }

    /**
     * 查询网关绑定/解绑命令状态
     * 
     * @param commandNo
     * @return
     */
    @GetMapping("/physical-command-status")
    @Operation(summary = "正式MQTT：查询门锁绑定/解绑命令状态")
    public CommonResult<GatewayPhysicalBindingService.CommandStatus> physicalCommandStatus(
            @RequestParam("commandNo") String commandNo) {
        return success(physicalBindingService.status(commandNo));
    }

    /**
     * 分页查询尚未绑定网关的子设备
     */
    /** 包含已绑定/待确认/不可绑定门锁的只读状态搜索，前端不再调用未绑定过滤接口。 */
    @GetMapping("/gateway-lock-search-page")
    public CommonResult<PageResult<IotDeviceRespVO>> gatewayLockSearchPage(
            @Valid IotDevicePageReqVO reqVO,
            @RequestParam(value = "excludeConfirmedCurrent", defaultValue = "false") boolean excludeConfirmedCurrent) {
        // 绑定弹窗的“待绑定候选”隐藏本网关已确认门锁；其他搜索方仍能查看全部绑定状态。
        return success(iotDeviceManagementService.searchGatewayLocks(reqVO, excludeConfirmedCurrent));
    }

    /**
     * 获取指定网关下的子设备列表
     */
    @GetMapping("/sub-device-list")
    public CommonResult<List<IotDeviceRespVO>> subDeviceList(
            @RequestParam Long gatewayId) {
        return success(iotDeviceManagementService.subDevices(gatewayId));
    }
}