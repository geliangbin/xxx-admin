package com.nexloko.lkl.module.hotel.controller.admin.roomtype;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.hotel.controller.admin.roomtype.vo.RoomTypePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.roomtype.vo.RoomTypeRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.roomtype.vo.RoomTypeSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomtype.RoomTypeDO;
import com.nexloko.lkl.module.hotel.service.roomtype.RoomTypeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import javax.validation.constraints.NotNull;
import java.io.IOException;
import java.util.List;

import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.EXPORT;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 房型")
@RestController
@RequestMapping("/hotel/room-type")
@Validated
public class RoomTypeController {

    @Resource
    private RoomTypeService roomTypeService;

    @PostMapping("/create")
    @Operation(summary = "创建房型")
    @PreAuthorize("@ss.hasPermission('hotel:room-type:create')")
    public CommonResult<Long> createRoomType(@Valid @RequestBody RoomTypeSaveReqVO createReqVO) {
        return success(roomTypeService.createRoomType(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新房型")
    @PreAuthorize("@ss.hasPermission('hotel:room-type:update')")
    public CommonResult<Boolean> updateRoomType(@Valid @RequestBody RoomTypeSaveReqVO updateReqVO) {
        roomTypeService.updateRoomType(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除房型")
    @Parameter(name = "id", description = "房型编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:room-type:delete')")
    public CommonResult<Boolean> deleteRoomType(
            @RequestParam("id") @NotNull(message = "房型编号不能为空") Long id,
            @RequestParam("storeId") @NotNull(message = "所属门店不能为空") Long storeId) {
        roomTypeService.deleteRoomType(id, storeId);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Operation(summary = "批量删除房型")
    @Parameter(name = "ids", description = "房型编号数组", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:room-type:delete')")
    public CommonResult<Boolean> deleteRoomTypeList(
            @RequestParam("ids") List<Long> ids,
            @RequestParam("storeId") @NotNull(message = "所属门店不能为空") Long storeId) {
        roomTypeService.deleteRoomTypeListByIds(ids, storeId);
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

    @GetMapping("/list-by-store-id")
    @Operation(summary = "根据门店ID获得房型列表")
    @Parameter(name = "storeId", description = "门店ID", required = true, example = "1")
    public CommonResult<List<RoomTypeRespVO>> getRoomTypeListByStoreId(
            @RequestParam("storeId") @NotNull(message = "所属门店不能为空") Long storeId) {
        List<RoomTypeDO> list = roomTypeService.getRoomTypeListByStoreId(storeId);
        return success(BeanUtils.toBean(list, RoomTypeRespVO.class));
    }

    @GetMapping("/list")
    @Operation(summary = "获得当前门店房型列表")
    public CommonResult<List<RoomTypeRespVO>> getRoomTypeList(
            @RequestParam("storeId") @NotNull(message = "所属门店不能为空") Long storeId) {
        List<RoomTypeDO> list = roomTypeService.getRoomTypeList(storeId);
        return success(BeanUtils.toBean(list, RoomTypeRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得房型分页")
    @PreAuthorize("@ss.hasPermission('hotel:room-type:query')")
    public CommonResult<PageResult<RoomTypeRespVO>> getRoomTypePage(@Valid RoomTypePageReqVO pageReqVO) {
        PageResult<RoomTypeDO> pageResult = roomTypeService.getRoomTypePage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, RoomTypeRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出房型 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:room-type:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportRoomTypeExcel(@Valid RoomTypePageReqVO pageReqVO,
                                    HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<RoomTypeDO> list = roomTypeService.getRoomTypePage(pageReqVO).getList();

        ExcelUtils.write(
                response,
                "房型.xls",
                "数据",
                RoomTypeRespVO.class,
                BeanUtils.toBean(list, RoomTypeRespVO.class)
        );
    }

}