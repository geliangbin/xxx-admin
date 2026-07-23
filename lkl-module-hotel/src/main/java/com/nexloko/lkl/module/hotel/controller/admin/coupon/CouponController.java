package com.nexloko.lkl.module.hotel.controller.admin.coupon;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.hotel.controller.admin.coupon.vo.CouponPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.coupon.vo.CouponRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.coupon.vo.CouponSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.coupon.vo.CouponVerifyReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.coupon.vo.CouponVerifyRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.coupon.CouponDO;
import com.nexloko.lkl.module.hotel.service.coupon.CouponService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.io.IOException;
import java.util.List;

import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.EXPORT;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 权益券/核销券")
@RestController
@RequestMapping("/hotel/coupon")
@Validated
@Slf4j
public class CouponController {

    @Resource
    private CouponService couponService;

    @PostMapping("/create")
    @Operation(summary = "发放/创建权益券")
    @PreAuthorize("@ss.hasPermission('hotel:coupon:create')")
    public CommonResult<Long> createCoupon(@Valid @RequestBody CouponSaveReqVO createReqVO) {
        return success(couponService.createCoupon(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新权益券")
    @PreAuthorize("@ss.hasPermission('hotel:coupon:update')")
    public CommonResult<Boolean> updateCoupon(@Valid @RequestBody CouponSaveReqVO updateReqVO) {
        couponService.updateCoupon(updateReqVO);
        return success(true);
    }

    @PostMapping("/verify")
    @Operation(summary = "公共核销权益券（PC后台/B端小程序传同样参数）")
    @PreAuthorize("@ss.hasPermission('hotel:coupon:verify')")
    public CommonResult<CouponVerifyRespVO> verifyCoupon(@Valid @RequestBody CouponVerifyReqVO reqVO) {
        return success(couponService.verifyCoupon(reqVO));
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除权益券")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:coupon:delete')")
    public CommonResult<Boolean> deleteCoupon(@RequestParam("id") Long id) {
        couponService.deleteCoupon(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除权益券")
    @PreAuthorize("@ss.hasPermission('hotel:coupon:delete')")
    public CommonResult<Boolean> deleteCouponList(@RequestParam("ids") List<Long> ids) {
        couponService.deleteCouponListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得权益券")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('hotel:coupon:query')")
    public CommonResult<CouponRespVO> getCoupon(@RequestParam("id") Long id) {
        CouponDO coupon = couponService.getCoupon(id);
        CouponRespVO vo = BeanUtils.toBean(coupon, CouponRespVO.class);
        fillCompatibleFields(vo);
        return success(vo);
    }

    @GetMapping("/page")
    @Operation(summary = "获得权益券分页")
    @PreAuthorize("@ss.hasPermission('hotel:coupon:query')")
    public CommonResult<PageResult<CouponRespVO>> getCouponPage(@Valid CouponPageReqVO pageReqVO) {
        PageResult<CouponDO> pageResult = couponService.getCouponPage(pageReqVO);
        PageResult<CouponRespVO> voPage = BeanUtils.toBean(pageResult, CouponRespVO.class);
        if (voPage != null && voPage.getList() != null) {
            voPage.getList().forEach(this::fillCompatibleFields);
        }
        return success(voPage);
    }

    @GetMapping("/list")
    @Operation(summary = "获得权益券列表（不分页）")
    @PreAuthorize("@ss.hasPermission('hotel:coupon:query')")
    public CommonResult<List<CouponRespVO>> getCouponList(@Valid CouponPageReqVO pageReqVO) {
        List<CouponDO> list = couponService.getCouponList(pageReqVO);
        List<CouponRespVO> voList = BeanUtils.toBean(list, CouponRespVO.class);
        voList.forEach(this::fillCompatibleFields);
        return success(voList);
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出权益券 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:coupon:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportCouponExcel(@Valid CouponPageReqVO pageReqVO, HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<CouponDO> list = couponService.getCouponPage(pageReqVO).getList();
        List<CouponRespVO> voList = BeanUtils.toBean(list, CouponRespVO.class);
        voList.forEach(this::fillCompatibleFields);
        ExcelUtils.write(response, "权益券.xls", "数据", CouponRespVO.class, voList);
    }

    /** 兼容旧前端字段：原来页面使用 updater 展示核销人。 */
    private void fillCompatibleFields(CouponRespVO vo) {
        if (vo == null) {
            return;
        }
        vo.setUpdater(vo.getVerifyUser());
        if (vo.getRemainingCount() == null) {
            int number = vo.getNumber() == null ? 0 : vo.getNumber();
            int used = vo.getCouponCount() == null ? 0 : vo.getCouponCount();
            vo.setRemainingCount(Math.max(number - used, 0));
        }
    }
}
