package com.nexloko.lkl.module.hotel.controller.admin.coupontype;

import com.nexloko.lkl.module.hotel.controller.admin.floor.vo.FloorPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.floor.vo.FloorRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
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

import com.nexloko.lkl.module.hotel.controller.admin.coupontype.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.coupontype.CouponTypeDO;
import com.nexloko.lkl.module.hotel.service.coupontype.CouponTypeService;

@Tag(name = "管理后台 - 门店级权益券类型")
@RestController
@RequestMapping("/hotel/coupon-type")
@Validated
public class CouponTypeController {

    @Resource
    private CouponTypeService couponTypeService;

    @PostMapping("/create")
    @Operation(summary = "创建门店级权益券类型")
    @PreAuthorize("@ss.hasPermission('hotel:coupon-type:create')")
    public CommonResult<Long> createCouponType(@Valid @RequestBody CouponTypeSaveReqVO createReqVO) {
        return success(couponTypeService.createCouponType(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新门店级权益券类型")
    @PreAuthorize("@ss.hasPermission('hotel:coupon-type:update')")
    public CommonResult<Boolean> updateCouponType(@Valid @RequestBody CouponTypeSaveReqVO updateReqVO) {
        couponTypeService.updateCouponType(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除门店级权益券类型")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:coupon-type:delete')")
    public CommonResult<Boolean> deleteCouponType(@RequestParam("id") Long id) {
        couponTypeService.deleteCouponType(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除门店级权益券类型")
                @PreAuthorize("@ss.hasPermission('hotel:coupon-type:delete')")
    public CommonResult<Boolean> deleteCouponTypeList(@RequestParam("ids") List<Long> ids) {
        couponTypeService.deleteCouponTypeListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得门店级权益券类型")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    public CommonResult<CouponTypeRespVO> getCouponType(@RequestParam("id") Long id) {
        CouponTypeDO couponType = couponTypeService.getCouponType(id);
        return success(BeanUtils.toBean(couponType, CouponTypeRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得门店级权益券类型分页")
    //@PreAuthorize("@ss.hasPermission('hotel:coupon-type:query')")
    public CommonResult<PageResult<CouponTypeRespVO>> getCouponTypePage(@Valid CouponTypePageReqVO pageReqVO) {
        PageResult<CouponTypeDO> pageResult = couponTypeService.getCouponTypePage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, CouponTypeRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出门店级权益券类型 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:coupon-type:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportCouponTypeExcel(@Valid CouponTypePageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<CouponTypeDO> list = couponTypeService.getCouponTypePage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "门店级权益券类型.xls", "数据", CouponTypeRespVO.class,
                        BeanUtils.toBean(list, CouponTypeRespVO.class));
    }

    /**
     * 类型列表
     * @param reqVO
     * @return
     */
    @GetMapping("/list")
    @Operation(summary = "获得")
//    @PreAuthorize("@ss.hasPermission('hotel:coupon-type:query')")
    public CommonResult<List<CouponTypeRespVO>> getFloorList(@Valid CouponTypePageReqVO reqVO) {
        List<CouponTypeDO> list = couponTypeService.getCouponTypeList(reqVO);
        return success(BeanUtils.toBean(list, CouponTypeRespVO.class));
    }

}