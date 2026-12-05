package com.nexloko.lkl.module.hotel.controller.admin.advertise;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.hotel.controller.admin.advertise.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.advertise.AdvertiseDO;
import com.nexloko.lkl.module.hotel.service.advertise.AdvertiseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.io.IOException;
import java.util.List;

import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.EXPORT;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 广告管理")
@RestController
@RequestMapping("/hotel/advertise")
@Validated
public class AdvertiseController {

    @Resource
    private AdvertiseService advertiseService;

    @PostMapping("/create")
    @Operation(summary = "创建广告管理")
    public CommonResult<Long> createAdvertise(@Valid @RequestBody AdvertiseSaveReqVO createReqVO) {
        return success(advertiseService.createAdvertise(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新广告管理")
    public CommonResult<Boolean> updateAdvertise(@Valid @RequestBody AdvertiseSaveReqVO updateReqVO) {
        advertiseService.updateAdvertise(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除广告管理")
    public CommonResult<Boolean> deleteAdvertise(@Valid AdvertiseDeleteReqVO reqVO) {
        advertiseService.deleteAdvertise(reqVO);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除广告管理")
    public CommonResult<Boolean> deleteAdvertiseList(@RequestParam("ids") List<Long> ids) {
        advertiseService.deleteAdvertiseListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得广告管理")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    public CommonResult<AdvertiseRespVO> getAdvertise(@RequestParam("id") Long id) {
        AdvertiseDO advertise = advertiseService.getAdvertise(id);
        return success(BeanUtils.toBean(advertise, AdvertiseRespVO.class));
    }

    @GetMapping("/list")
    @Operation(summary = "获得广告管理列表")
    public CommonResult<List<AdvertiseRespVO>> getAdvertiseList(@Valid AdvertiseListReqVO reqVO) {
        List<AdvertiseDO> list = advertiseService.getAdvertiseList(reqVO);
        return success(BeanUtils.toBean(list, AdvertiseRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得广告管理分页")
    public CommonResult<PageResult<AdvertiseRespVO>> getAdvertisePage(@Valid AdvertisePageReqVO pageReqVO) {
        PageResult<AdvertiseDO> pageResult = advertiseService.getAdvertisePage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, AdvertiseRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出广告管理 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:advertise:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportAdvertiseExcel(@Valid AdvertisePageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<AdvertiseDO> list = advertiseService.getAdvertisePage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "广告管理.xls", "数据", AdvertiseRespVO.class,
                        BeanUtils.toBean(list, AdvertiseRespVO.class));
    }

}