package com.nexloko.lkl.module.hotel.controller.admin.roomclean;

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

import com.nexloko.lkl.module.hotel.controller.admin.roomclean.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomclean.RoomCleanDO;
import com.nexloko.lkl.module.hotel.service.roomclean.RoomCleanService;

@Tag(name = "管理后台 - 酒店房间打扫记录")
@RestController
@RequestMapping("/hotel/room-clean")
@Validated
public class RoomCleanController {

    @Resource
    private RoomCleanService roomCleanService;

    @PostMapping("/create")
    @Operation(summary = "创建酒店房间打扫记录")
    @PreAuthorize("@ss.hasPermission('hotel:room-clean:create')")
    public CommonResult<Long> createRoomClean(@Valid @RequestBody RoomCleanSaveReqVO createReqVO) {
        return success(roomCleanService.createRoomClean(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新酒店房间打扫记录")
    @PreAuthorize("@ss.hasPermission('hotel:room-clean:update')")
    public CommonResult<Boolean> updateRoomClean(@Valid @RequestBody RoomCleanSaveReqVO updateReqVO) {
        roomCleanService.updateRoomClean(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除酒店房间打扫记录")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:room-clean:delete')")
    public CommonResult<Boolean> deleteRoomClean(@RequestParam("id") Long id) {
        roomCleanService.deleteRoomClean(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除酒店房间打扫记录")
                @PreAuthorize("@ss.hasPermission('hotel:room-clean:delete')")
    public CommonResult<Boolean> deleteRoomCleanList(@RequestParam("ids") List<Long> ids) {
        roomCleanService.deleteRoomCleanListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得酒店房间打扫记录")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('hotel:room-clean:query')")
    public CommonResult<RoomCleanRespVO> getRoomClean(@RequestParam("id") Long id) {
        RoomCleanDO roomClean = roomCleanService.getRoomClean(id);
        return success(BeanUtils.toBean(roomClean, RoomCleanRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得酒店房间打扫记录分页")
    @PreAuthorize("@ss.hasPermission('hotel:room-clean:query')")
    public CommonResult<PageResult<RoomCleanRespVO>> getRoomCleanPage(@Valid RoomCleanPageReqVO pageReqVO) {
        PageResult<RoomCleanDO> pageResult = roomCleanService.getRoomCleanPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, RoomCleanRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出酒店房间打扫记录 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:room-clean:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportRoomCleanExcel(@Valid RoomCleanPageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<RoomCleanDO> list = roomCleanService.getRoomCleanPage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "酒店房间打扫记录.xls", "数据", RoomCleanRespVO.class,
                        BeanUtils.toBean(list, RoomCleanRespVO.class));
    }

}