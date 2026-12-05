package com.nexloko.lkl.module.hotel.controller.app.room;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.*;
import com.nexloko.lkl.module.hotel.controller.admin.roomtype.vo.RoomTypeRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomtype.RoomTypeDO;
import com.nexloko.lkl.module.hotel.service.floor.FloorService;
import com.nexloko.lkl.module.hotel.service.room.RoomService;
import com.nexloko.lkl.module.hotel.service.roomtype.RoomTypeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;


@Tag(name = "企业端 - 房间")
@RestController
@RequestMapping("/hotel/room")
@Validated
@Slf4j
public class AppRoomController {

    @Resource
    private RoomService roomService;

    @Resource
    private FloorService floorService;

    @Resource
    private RoomTypeService roomTypeService;


    /**
     * 房态
     * @param pageReqVO
     * @return
     */
    @GetMapping("/page")
    @Operation(summary = "根据门店ID获得房态列表")
    @Parameter(name = "storeId", description = "门店ID", required = true, example = "1")
    public CommonResult<PageResult<RoomStatusRespVO>> getRoomStatusPage(@Valid RoomStatusPageReqVO pageReqVO) {
        return success(roomService.getRoomStatusPage(pageReqVO));
    }

    /**
     * B 端小程序换房目标房间列表。
     */
    @GetMapping("/change-room-target-list")
    @Operation(summary = "B端小程序 - 查询可换房目标房间列表")
    @Parameters({
            @Parameter(name = "storeId", description = "门店ID", required = true, example = "47"),
            @Parameter(name = "oldRoomId", description = "当前原房间ID，可选，用于排除当前房间", example = "1001"),
            @Parameter(name = "oldOrderId", description = "当前原入住单ID，可选；oldRoomId为空时用于解析原房间", example = "2001")
    })
    public CommonResult<List<RoomStatusRespVO>> getChangeRoomTargetList(
            @RequestParam("storeId") Long storeId,
            @RequestParam(value = "oldRoomId", required = false) Long oldRoomId,
            @RequestParam(value = "oldOrderId", required = false) Long oldOrderId) {
        return success(roomService.getChangeRoomTargetList(storeId, oldRoomId, oldOrderId));
    }


    @PutMapping("/cleaned")
    @Operation(summary = "切换房间清洁状态")
    public CommonResult<Boolean> cleaned(@Valid @RequestBody RoomCleanedReqVO reqVO) {
        roomService.cleaned(reqVO);
        return success(true);
    }

    @GetMapping("/status-stats")
    @Operation(summary = "获得房态统计")
    @Parameters({
            @Parameter(name = "storeId", description = "门店ID", required = true, example = "1"),
            @Parameter(name = "period", description = "统计周期：today/yesterday/last7days/last30days/thisMonth/lastMonth", example = "today")
    })
    public CommonResult<RoomStatusStatsRespVO> getRoomStatusStats(
            @RequestParam("storeId") Long storeId,
            @RequestParam(value = "period", defaultValue = "today") String period) {
        return success(roomService.getRoomStatusStats(storeId, period));
    }


    @PostMapping("/batchAdd")
    @Operation(summary = "批量创建房间")
//    @PreAuthorize("@ss.hasPermission('hotel:room:batchcreate')")
    public CommonResult<RoomBatchAddRespVO> batchAddRoom(@Valid @RequestBody RoomBatchSaveReqVO batchReqVO) {
        return success(roomService.batchAddRoom(batchReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新房间")
//    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    public CommonResult<Boolean> updateRoom(@Valid @RequestBody RoomSaveReqVO updateReqVO) {
        roomService.updateRoom(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除房间")
    @Parameters({
            @Parameter(name = "id", description = "房间编号", required = true, example = "1"),
            @Parameter(name = "storeId", description = "所属门店 ID", required = true, example = "35")
    })
//    @PreAuthorize("@ss.hasPermission('hotel:room:delete')")
    public CommonResult<Boolean> deleteRoom(
            @RequestParam("id") Long id,
            @RequestParam("storeId") Long storeId) {

        roomService.deleteRoom(id, storeId);
        return success(true);
    }


    @DeleteMapping("/delete-list")
    @Operation(summary = "批量删除房间")
    @Parameters({
            @Parameter(name = "ids", description = "房间编号，支持英文逗号分隔", required = true),
            @Parameter(name = "storeId", description = "所属门店 ID", required = true, example = "35")
    })
//    @PreAuthorize("@ss.hasPermission('hotel:room:delete')")
    public CommonResult<Boolean> deleteRoomList(@RequestParam("ids") List<Long> ids,
                                                @RequestParam("storeId") Long storeId) {
        roomService.deleteRoomListByIds(ids, storeId);
        return success(true);
    }

    @PostMapping("/create")
    @Operation(summary = "创建房间")
//    @PreAuthorize("@ss.hasPermission('hotel:room:create')")
    public CommonResult<Long> createRoom(@Valid @RequestBody RoomSaveReqVO createReqVO) {
        return success(roomService.createRoom(createReqVO));
    }

    @GetMapping("/get")
    @Operation(summary = "获得房间")
    @Parameters({
            @Parameter(name = "id", description = "房间编号", required = true, example = "1024"),
            @Parameter(name = "storeId", description = "门店 ID", required = true, example = "35")
    })
    public CommonResult<RoomRespVO> getRoom(@RequestParam("id") Long id,
                                            @RequestParam("storeId") Long storeId) {
        RoomDO room = roomService.getRoom(id, storeId);
        RoomRespVO respVO = BeanUtils.toBean(room, RoomRespVO.class);
        
        if (room.getFloorId() != null) {
            FloorDO floor = floorService.getFloor(room.getFloorId(), storeId);
            if (floor != null) {
                respVO.setFloorName(floor.getName());
            }
        }
        
        if (room.getTypeId() != null) {
            RoomTypeDO roomType = roomTypeService.getRoomType(room.getTypeId(), storeId);
            if (roomType != null) {
                respVO.setTypeName(roomType.getName());
                respVO.setTypeCode(roomType.getRoomType() != null ? roomType.getRoomType() : roomType.getCode());
            }
        }
        
        List<RoomTypeDO> roomTypeList = roomTypeService.getRoomTypeListByStoreId(storeId);
        respVO.setRoomTypeList(BeanUtils.toBean(roomTypeList, RoomTypeRespVO.class));
        
        return success(respVO);
    }
}