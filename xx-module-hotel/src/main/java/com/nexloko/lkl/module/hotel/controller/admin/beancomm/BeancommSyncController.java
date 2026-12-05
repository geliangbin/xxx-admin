package com.nexloko.lkl.module.hotel.controller.admin.beancomm;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.*;
import com.nexloko.lkl.module.hotel.service.beancomm.BeancommSyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 翼数开放平台数据同步")
@RestController
@RequestMapping("/hotel/beancomm/sync")
@Validated
public class BeancommSyncController {

    @Resource
    private BeancommSyncService beancommSyncService;

    @GetMapping("/hotels")
    @Operation(summary = "查询翼数酒店列表")
    @PreAuthorize("@ss.hasPermission('hotel:store:query')")
    public CommonResult<List<BeancommHotelSimpleRespVO>> listRemoteHotels() {
        return success(beancommSyncService.listRemoteHotels());
    }


    @GetMapping("/store-binding")
    @Operation(summary = "查询当前门店翼数酒店绑定状态")
    @Parameter(name = "storeId", description = "门店ID", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:store:query')")
    public CommonResult<BeancommStoreBindingRespVO> getStoreBinding(@RequestParam("storeId") Long storeId) {
        return success(beancommSyncService.getStoreBinding(storeId));
    }

    @GetMapping("/local-rooms")
    @Operation(summary = "查询我方门店房间列表", description = "用于翼数房间人工绑定下拉框，带楼层展示信息")
    @Parameter(name = "storeId", description = "门店ID", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:room:query')")
    public CommonResult<List<BeancommLocalRoomSimpleRespVO>> listLocalRooms(@RequestParam("storeId") Long storeId) {
        return success(beancommSyncService.listLocalRooms(storeId));
    }

    @PostMapping("/bind-hotel")
    @Operation(summary = "绑定我方门店与翼数酒店")
    @PreAuthorize("@ss.hasPermission('hotel:store:update')")
    public CommonResult<Boolean> bindHotel(@Valid @RequestBody BeancommHotelBindReqVO reqVO) {
        return success(beancommSyncService.bindHotel(reqVO));
    }

    @PostMapping("/rebind-hotel")
    @Operation(summary = "修改翼数酒店绑定并全量重新同步", description = "绑定变化时先清理当前门店旧的翼数房间映射和翼数设备绑定，再按新酒店最新数据重新同步")
    @PreAuthorize("@ss.hasPermission('hotel:store:update') and @ss.hasPermission('hotel:room:update')")
    public CommonResult<BeancommRebindSyncResultVO> rebindHotelAndSync(@Valid @RequestBody BeancommHotelBindReqVO reqVO) {
        return success(beancommSyncService.rebindHotelAndSync(reqVO));
    }

    @PostMapping("/rooms")
    @Operation(summary = "同步翼数房间映射", description = "优先按已绑定UUID、楼层+房号自动匹配；多楼栋同楼层同房号时标记冲突，由人工绑定")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    public CommonResult<BeancommRoomSyncResultVO> syncRooms(@Valid @RequestBody BeancommRoomSyncReqVO reqVO) {
        return success(beancommSyncService.syncRooms(reqVO));
    }

    @PostMapping("/bind-room")
    @Operation(summary = "手工绑定单个房间")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    public CommonResult<Boolean> bindRoom(@Valid @RequestBody BeancommRoomManualBindReqVO reqVO) {
        return success(beancommSyncService.bindRoom(reqVO));
    }

    @PostMapping("/room-devices")
    @Operation(summary = "同步房间全部翼数设备", description = "同步 room/info 返回的全部带有效 MAC 的翼数设备；无 MAC 设备不展示、不入库")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    public CommonResult<BeancommDeviceSyncResultVO> syncRoomDevices(@Valid @RequestBody BeancommRoomSyncReqVO reqVO) {
        return success(beancommSyncService.syncRoomDevices(reqVO));
    }

    @PostMapping("/plug-card-devices")
    @Operation(summary = "兼容旧入口：同步全部翼数设备", description = "实际会同步全部带有效 MAC 的翼数设备")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    public CommonResult<BeancommDeviceSyncResultVO> syncPlugCardDevices(@Valid @RequestBody BeancommRoomSyncReqVO reqVO) {
        return success(beancommSyncService.syncPlugCardDevices(reqVO));
    }

    @GetMapping("/room-devices")
    @Operation(summary = "查询我方房间已同步的翼数设备")
    @Parameters({
            @Parameter(name = "storeId", description = "门店ID", required = true),
            @Parameter(name = "roomId", description = "房间ID", required = true),
            @Parameter(name = "refreshStatus", description = "是否实时刷新翼数状态")
    })
    @PreAuthorize("@ss.hasPermission('hotel:room:query')")
    public CommonResult<List<BeancommRoomDeviceRespVO>> listRoomDevices(@RequestParam("storeId") Long storeId,
                                                                        @RequestParam("roomId") Long roomId,
                                                                        @RequestParam(value = "refreshStatus", required = false) Boolean refreshStatus) {
        return success(beancommSyncService.listRoomDevices(storeId, roomId, refreshStatus));
    }
}
