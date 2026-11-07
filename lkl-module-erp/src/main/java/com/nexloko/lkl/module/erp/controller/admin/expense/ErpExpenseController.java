package com.nexloko.lkl.module.erp.controller.admin.expense;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.excel.core.util.AttachmentExcelUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.erp.controller.admin.expense.vo.ErpExpensePageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.expense.vo.ErpExpenseRespVO;
import com.nexloko.lkl.module.erp.controller.admin.expense.vo.ErpExpenseSaveReqVO;
import com.nexloko.lkl.module.erp.convert.expense.ErpExpenseConvert;
import com.nexloko.lkl.module.erp.dal.dataobject.expense.ErpExpenseDO;
import com.nexloko.lkl.module.erp.service.expense.ErpExpenseService;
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

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - ERP 费用")
@RestController
@RequestMapping("/erp/expense")
@Validated
public class ErpExpenseController {

    @Resource
    private ErpExpenseService expenseService;

    @PostMapping("/create")
    @Operation(summary = "创建费用记录")
    @PreAuthorize("@ss.hasPermission('erp:expense:create')")
    public CommonResult<Long> createExpense(@Valid @RequestBody ErpExpenseSaveReqVO createReqVO) {
        return success(expenseService.createExpense(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新费用记录")
    @PreAuthorize("@ss.hasPermission('erp:expense:update')")
    public CommonResult<Boolean> updateExpense(@Valid @RequestBody ErpExpenseSaveReqVO updateReqVO) {
        expenseService.updateExpense(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除费用记录")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('erp:expense:delete')")
    public CommonResult<Boolean> deleteExpense(@RequestParam("id") Long id) {
        expenseService.deleteExpense(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得费用记录")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('erp:expense:query')")
    public CommonResult<ErpExpenseRespVO> getExpense(@RequestParam("id") Long id) {
        ErpExpenseDO expense = expenseService.getExpense(id);
        return success(ErpExpenseConvert.INSTANCE.convert(expense));
    }

    @GetMapping("/page")
    @Operation(summary = "获得费用记录分页")
    @PreAuthorize("@ss.hasPermission('erp:expense:query')")
    public CommonResult<PageResult<ErpExpenseRespVO>> getExpensePage(@Valid ErpExpensePageReqVO pageReqVO) {
        PageResult<ErpExpenseDO> pageResult = expenseService.getExpensePage(pageReqVO);
        return success(ErpExpenseConvert.INSTANCE.convertPage(pageResult));
    }

    @GetMapping("/list-all-simple")
    @Operation(summary = "获取费用记录精简信息列表")
    public CommonResult<List<ErpExpenseRespVO>> getSimpleExpenseList() {
        List<ErpExpenseDO> list = expenseService.getExpenseList();
        return success(ErpExpenseConvert.INSTANCE.convertList(list));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出费用记录 Excel")
    @PreAuthorize("@ss.hasPermission('erp:expense:export')")
    public void exportExpenseExcel(@Valid ErpExpensePageReqVO pageReqVO,
            HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<ErpExpenseDO> list = expenseService.getExpensePage(pageReqVO).getList();
        List<ErpExpenseRespVO> voList = ErpExpenseConvert.INSTANCE.convertList(list);
        for (ErpExpenseRespVO vo : voList) {
            List<String> images = AttachmentExcelUtils.filterImages(vo.getAttachments());
            List<String> files = AttachmentExcelUtils.filterFiles(vo.getAttachments());
            vo.setAttachmentImages(images != null ? String.join("\n", images) : null);
            vo.setAttachmentFiles(files != null ? String.join("\n", files) : null);
        }
        ExcelUtils.write(response, "费用记录数据.xls", "数据", ErpExpenseRespVO.class, voList);
    }

}