package com.nexloko.lkl.module.hotel.controller.app.room;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.service.room.RoomService;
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

    @GetMapping("/page")
    @Operation(summary = "根据门店ID获得房态列表")
    @Parameter(name = "storeId", description = "门店ID", required = true, example = "1")
    public CommonResult<List<RoomStatusRespVO>> getRoomStatusListByStoreId(@RequestParam("storeId") Long storeId) {
        return success(roomService.getRoomStatusListByStoreId(storeId));
    }

    @PutMapping("/cleaned")
    @Operation(summary = "切换房间清洁状态")
    public CommonResult<Boolean> cleaned(@Valid @RequestBody RoomCleanedReqVO reqVO) {
        roomService.cleaned(reqVO);
        return success(true);
    }


    @PostMapping("/batchAdd")
    @Operation(summary = "批量创建房间")
    @PreAuthorize("@ss.hasPermission('hotel:room:batchcreate')")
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

}