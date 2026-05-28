package com.nexloko.lkl.module.hotel.controller.admin.coupon;

import lombok.extern.slf4j.Slf4j;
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

import com.nexloko.lkl.module.hotel.controller.admin.coupon.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.coupon.CouponDO;
import com.nexloko.lkl.module.hotel.service.coupon.CouponService;

@Tag(name = "管理后台 - 核销劵")
@RestController
@RequestMapping("/hotel/coupon")
@Validated
@Slf4j
public class CouponController {

    @Resource
    private CouponService couponService;

    @PostMapping("/create")
    @Operation(summary = "创建核销劵")
    @PreAuthorize("@ss.hasPermission('hotel:coupon:create')")
    public CommonResult<Long> createCoupon(@Valid @RequestBody CouponSaveReqVO createReqVO) {
        long start = System.currentTimeMillis();
        log.info("[createCoupon] 开始创建核销劵，请求参数：{}", createReqVO);
        try {
            Long id = couponService.createCoupon(createReqVO);
            log.info("[createCoupon] 创建核销劵成功，id：{}，耗时：{} ms", id, System.currentTimeMillis() - start);
            return success(id);
        } catch (Exception e) {
            log.error("[createCoupon] 创建核销劵失败，请求参数：{}，耗时：{} ms",
                    createReqVO, System.currentTimeMillis() - start, e);
            throw e;
        }
    }

    @PutMapping("/update")
    @Operation(summary = "更新核销劵")
    @PreAuthorize("@ss.hasPermission('hotel:coupon:update')")
    public CommonResult<Boolean> updateCoupon(@Valid @RequestBody CouponSaveReqVO updateReqVO) {
        couponService.updateCoupon(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除核销劵")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:coupon:delete')")
    public CommonResult<Boolean> deleteCoupon(@RequestParam("id") Long id) {
        couponService.deleteCoupon(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除核销劵")
                @PreAuthorize("@ss.hasPermission('hotel:coupon:delete')")
    public CommonResult<Boolean> deleteCouponList(@RequestParam("ids") List<Long> ids) {
        couponService.deleteCouponListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得核销劵")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('hotel:coupon:query')")
    public CommonResult<CouponRespVO> getCoupon(@RequestParam("id") Long id) {
        CouponDO coupon = couponService.getCoupon(id);
        return success(BeanUtils.toBean(coupon, CouponRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得核销劵分页")
    @PreAuthorize("@ss.hasPermission('hotel:coupon:query')")
    public CommonResult<PageResult<CouponRespVO>> getCouponPage(@Valid CouponPageReqVO pageReqVO) {
        PageResult<CouponDO> pageResult = couponService.getCouponPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, CouponRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出核销劵 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:coupon:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportCouponExcel(@Valid CouponPageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<CouponDO> list = couponService.getCouponPage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "核销劵.xls", "数据", CouponRespVO.class,
                        BeanUtils.toBean(list, CouponRespVO.class));
    }

}