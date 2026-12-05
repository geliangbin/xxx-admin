package com.nexloko.lkl.module.hotel.controller.app.roomtype;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.roomtype.vo.RoomTypePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.roomtype.vo.RoomTypeRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.roomtype.vo.RoomTypeSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.app.roomtype.vo.RoomTypeWithRoomsRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomtype.RoomTypeDO;
import com.nexloko.lkl.module.hotel.service.roomtype.RoomTypeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import javax.validation.constraints.NotNull;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "企业端 - 房型")
@RestController
@RequestMapping("/hotel/room/type")
@Validated
public class AppRoomTypeController {

    @Resource
    private RoomTypeService roomTypeService;

    @GetMapping("/list")
    @Operation(summary = "获得当前门店房型列表")
    public CommonResult<List<RoomTypeRespVO>> getRoomTypeList(
            @RequestParam("storeId") @NotNull(message = "所属门店不能为空") Long storeId) {
        List<RoomTypeDO> list = roomTypeService.getRoomTypeList(storeId);
        return success(BeanUtils.toBean(list, RoomTypeRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得房型分页列表（包含房间信息）")
    public CommonResult<List<RoomTypeWithRoomsRespVO>> getRoomTypePage(@Valid RoomTypePageReqVO reqVO) {
        List<RoomTypeWithRoomsRespVO> result = roomTypeService.getRoomTypePageWithRooms(reqVO);
        return success(result);
    }

    @PostMapping("/create")
    @Operation(summary = "创建房型")
    public CommonResult<Long> createRoomType(@Valid @RequestBody RoomTypeSaveReqVO createReqVO) {
        return success(roomTypeService.createRoomType(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新房型")
    public CommonResult<Boolean> updateRoomType(@Valid @RequestBody RoomTypeSaveReqVO updateReqVO) {
        roomTypeService.updateRoomType(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除房型")
    @Parameter(name = "id", description = "房型编号", required = true)
    public CommonResult<Boolean> deleteRoomType(
            @RequestParam("id") @NotNull(message = "房型编号不能为空") Long id,
            @RequestParam("storeId") @NotNull(message = "所属门店不能为空") Long storeId) {
        roomTypeService.deleteRoomType(id, storeId);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Operation(summary = "批量删除房型")
    @Parameter(name = "ids", description = "房型编号，支持英文逗号分隔", required = true)
    public CommonResult<Boolean> deleteRoomTypeList(
            @RequestParam("ids") String ids,
            @RequestParam("storeId") @NotNull(message = "所属门店不能为空") Long storeId) {
        List<Long> idList = Arrays.stream(ids.split(","))
                .map(Long::parseLong)
                .collect(Collectors.toList());
        roomTypeService.deleteRoomTypeListByIds(idList, storeId);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得房型")
    @Parameter(name = "id", description = "房型编号", required = true, example = "1024")
    public CommonResult<RoomTypeRespVO> getRoomType(
            @RequestParam("id") @NotNull(message = "房型编号不能为空") Long id,
            @RequestParam("storeId") @NotNull(message = "所属门店不能为空") Long storeId) {
        RoomTypeDO roomType = roomTypeService.getRoomType(id, storeId);
        return success(BeanUtils.toBean(roomType, RoomTypeRespVO.class));
    }
}