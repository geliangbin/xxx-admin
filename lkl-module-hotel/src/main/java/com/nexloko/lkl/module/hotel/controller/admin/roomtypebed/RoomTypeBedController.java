package com.nexloko.lkl.module.hotel.controller.admin.roomtypebed;

import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.security.access.prepost.PreAuthorize;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Operation;

import javax.validation.constraints.*;
import javax.validation.*;
import javax.servlet.http.*;
import java.util.*;
import java.io.IOException;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.*;

import com.nexloko.lkl.module.hotel.controller.admin.roomtypebed.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomtypebed.RoomTypeBedDO;
import com.nexloko.lkl.module.hotel.service.roomtypebed.RoomTypeBedService;

@Tag(name = "管理后台 - 房间类型-床位类型关联")
@RestController
@RequestMapping("/hotel/room-type-bed")
@Validated
public class RoomTypeBedController {

    @Resource
    private RoomTypeBedService roomTypeBedService;

    @PostMapping("/create")
    @Operation(summary = "创建房间类型-床位类型关联")
    @PreAuthorize("@ss.hasPermission('hotel:room-type-bed:create')")
    public CommonResult<Long> createRoomTypeBed(@Valid @RequestBody RoomTypeBedSaveReqVO createReqVO) {
        return success(roomTypeBedService.createRoomTypeBed(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新房间类型-床位类型关联")
    @PreAuthorize("@ss.hasPermission('hotel:room-type-bed:update')")
    public CommonResult<Boolean> updateRoomTypeBed(@Valid @RequestBody RoomTypeBedSaveReqVO updateReqVO) {
        roomTypeBedService.updateRoomTypeBed(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除房间类型-床位类型关联")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:room-type-bed:delete')")
    public CommonResult<Boolean> deleteRoomTypeBed(@RequestParam("id") Long id) {
        roomTypeBedService.deleteRoomTypeBed(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除房间类型-床位类型关联")
                @PreAuthorize("@ss.hasPermission('hotel:room-type-bed:delete')")
    public CommonResult<Boolean> deleteRoomTypeBedList(@RequestParam("ids") List<Long> ids) {
        roomTypeBedService.deleteRoomTypeBedListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得房间类型-床位类型关联")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('hotel:room-type-bed:query')")
    public CommonResult<RoomTypeBedRespVO> getRoomTypeBed(@RequestParam("id") Long id) {
        RoomTypeBedDO roomTypeBed = roomTypeBedService.getRoomTypeBed(id);
        return success(BeanUtils.toBean(roomTypeBed, RoomTypeBedRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得房间类型-床位类型关联分页")
    @PreAuthorize("@ss.hasPermission('hotel:room-type-bed:query')")
    public CommonResult<PageResult<RoomTypeBedRespVO>> getRoomTypeBedPage(@Valid RoomTypeBedPageReqVO pageReqVO) {
        PageResult<RoomTypeBedDO> pageResult = roomTypeBedService.getRoomTypeBedPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, RoomTypeBedRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出房间类型-床位类型关联 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:room-type-bed:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportRoomTypeBedExcel(@Valid RoomTypeBedPageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<RoomTypeBedDO> list = roomTypeBedService.getRoomTypeBedPage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "房间类型-床位类型关联.xls", "数据", RoomTypeBedRespVO.class,
                        BeanUtils.toBean(list, RoomTypeBedRespVO.class));
    }


    @GetMapping("/list")
    @Operation(summary = "获得房间类型-床位类型关联列表")
    @PreAuthorize("@ss.hasPermission('hotel:room-type-bed:query')")
    public CommonResult<List<RoomTypeBedRespVO>> getRoomTypeBedList(@Valid RoomTypeBedListReqVO listReqVO) {
        List<RoomTypeBedDO> list = roomTypeBedService.getRoomTypeBedList();
        return success(BeanUtils.toBean(list, RoomTypeBedRespVO.class));
    }

}