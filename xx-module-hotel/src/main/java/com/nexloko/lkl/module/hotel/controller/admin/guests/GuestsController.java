package com.nexloko.lkl.module.hotel.controller.admin.guests;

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

import com.nexloko.lkl.module.hotel.controller.admin.guests.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.guests.GuestsDO;
import com.nexloko.lkl.module.hotel.service.guests.GuestsService;

@Tag(name = "管理后台 - 入住人（客人）")
@RestController
@RequestMapping("/hotel/guests")
@Validated
public class GuestsController {

    @Resource
    private GuestsService guestsService;

    @PostMapping("/create")
    @Operation(summary = "创建入住人（客人）")
    @PreAuthorize("@ss.hasPermission('hotel:guests:create')")
    public CommonResult<Long> createGuests(@Valid @RequestBody GuestsSaveReqVO createReqVO) {
        return success(guestsService.createGuests(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新入住人（客人）")
    @PreAuthorize("@ss.hasPermission('hotel:guests:update')")
    public CommonResult<Boolean> updateGuests(@Valid @RequestBody GuestsSaveReqVO updateReqVO) {
        guestsService.updateGuests(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除入住人（客人）")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:guests:delete')")
    public CommonResult<Boolean> deleteGuests(@RequestParam("id") Long id) {
        guestsService.deleteGuests(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除入住人（客人）")
                @PreAuthorize("@ss.hasPermission('hotel:guests:delete')")
    public CommonResult<Boolean> deleteGuestsList(@RequestParam("ids") List<Long> ids) {
        guestsService.deleteGuestsListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得入住人（客人）")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('hotel:guests:query')")
    public CommonResult<GuestsRespVO> getGuests(@RequestParam("id") Long id) {
        GuestsDO guests = guestsService.getGuests(id);
        return success(BeanUtils.toBean(guests, GuestsRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得入住人（客人）分页")
    @PreAuthorize("@ss.hasPermission('hotel:guests:query')")
    public CommonResult<PageResult<GuestsRespVO>> getGuestsPage(@Valid GuestsPageReqVO pageReqVO) {
        PageResult<GuestsDO> pageResult = guestsService.getGuestsPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, GuestsRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出入住人（客人） Excel")
    @PreAuthorize("@ss.hasPermission('hotel:guests:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportGuestsExcel(@Valid GuestsPageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<GuestsDO> list = guestsService.getGuestsPage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "入住人（客人）.xls", "数据", GuestsRespVO.class,
                        BeanUtils.toBean(list, GuestsRespVO.class));
    }

}