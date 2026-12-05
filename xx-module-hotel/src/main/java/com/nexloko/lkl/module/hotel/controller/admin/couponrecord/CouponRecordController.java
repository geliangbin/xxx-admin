package com.nexloko.lkl.module.hotel.controller.admin.couponrecord;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.hotel.controller.admin.couponrecord.vo.CouponRecordPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.couponrecord.vo.CouponRecordRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.couponrecord.CouponRecordDO;
import com.nexloko.lkl.module.hotel.service.couponrecord.CouponRecordService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.io.IOException;
import java.util.List;

import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.EXPORT;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 权益券核销记录")
@RestController
@RequestMapping("/hotel/coupon-record")
@Validated
public class CouponRecordController {

    @Resource
    private CouponRecordService couponRecordService;

    @GetMapping("/page")
    @Operation(summary = "获得权益券核销记录分页")
//    @PreAuthorize("@ss.hasPermission('hotel:coupon-record:query')")
    public CommonResult<PageResult<CouponRecordRespVO>> getCouponRecordPage(@Valid CouponRecordPageReqVO pageReqVO) {
        PageResult<CouponRecordDO> pageResult = couponRecordService.getCouponRecordPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, CouponRecordRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出权益券核销记录 Excel")
//    @PreAuthorize("@ss.hasPermission('hotel:coupon-record:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportCouponRecordExcel(@Valid CouponRecordPageReqVO pageReqVO, HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<CouponRecordDO> list = couponRecordService.getCouponRecordList(pageReqVO);
        ExcelUtils.write(response, "权益券核销记录.xls", "数据", CouponRecordRespVO.class,
                BeanUtils.toBean(list, CouponRecordRespVO.class));
    }
}
