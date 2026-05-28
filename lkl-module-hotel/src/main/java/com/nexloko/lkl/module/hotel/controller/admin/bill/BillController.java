package com.nexloko.lkl.module.hotel.controller.admin.bill;

import com.nexloko.lkl.module.hotel.controller.admin.bill.vo.BillPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.bill.vo.BillRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.bill.vo.BillSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.bill.BillDO;
import com.nexloko.lkl.module.hotel.service.bill.BillService;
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


@Tag(name = "管理后台 - 酒店发票管理")
@RestController
@RequestMapping("/h/bill")
@Validated
public class BillController {

    @Resource
    private BillService billService;

    @PostMapping("/create")
    @Operation(summary = "创建酒店发票管理")
    @PreAuthorize("@ss.hasPermission('h:bill:create')")
    public CommonResult<Long> createBill(@Valid @RequestBody BillSaveReqVO createReqVO) {
        return success(billService.createBill(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新酒店发票管理")
    @PreAuthorize("@ss.hasPermission('h:bill:update')")
    public CommonResult<Boolean> updateBill(@Valid @RequestBody BillSaveReqVO updateReqVO) {
        billService.updateBill(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除酒店发票管理")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('h:bill:delete')")
    public CommonResult<Boolean> deleteBill(@RequestParam("id") Long id) {
        billService.deleteBill(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除酒店发票管理")
                @PreAuthorize("@ss.hasPermission('h:bill:delete')")
    public CommonResult<Boolean> deleteBillList(@RequestParam("ids") List<Long> ids) {
        billService.deleteBillListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得酒店发票管理")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('h:bill:query')")
    public CommonResult<BillRespVO> getBill(@RequestParam("id") Long id) {
        BillDO bill = billService.getBill(id);
        return success(BeanUtils.toBean(bill, BillRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得酒店发票管理分页")
    @PreAuthorize("@ss.hasPermission('h:bill:query')")
    public CommonResult<PageResult<BillRespVO>> getBillPage(@Valid BillPageReqVO pageReqVO) {
        PageResult<BillDO> pageResult = billService.getBillPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, BillRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出酒店发票管理 Excel")
    @PreAuthorize("@ss.hasPermission('h:bill:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportBillExcel(@Valid BillPageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<BillDO> list = billService.getBillPage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "酒店发票管理.xls", "数据", BillRespVO.class,
                        BeanUtils.toBean(list, BillRespVO.class));
    }

}