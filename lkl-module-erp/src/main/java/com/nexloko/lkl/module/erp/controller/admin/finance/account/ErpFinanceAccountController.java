package com.nexloko.lkl.module.erp.controller.admin.finance.account;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.erp.controller.admin.finance.account.vo.ErpFinanceAccountPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.finance.account.vo.ErpFinanceAccountRespVO;
import com.nexloko.lkl.module.erp.controller.admin.finance.account.vo.ErpFinanceAccountSaveReqVO;
import com.nexloko.lkl.module.erp.convert.finance.account.ErpFinanceAccountConvert;
import com.nexloko.lkl.module.erp.dal.dataobject.finance.account.ErpFinanceAccountDO;
import com.nexloko.lkl.module.erp.service.finance.account.ErpFinanceAccountService;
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

@Tag(name = "管理后台 - ERP 账户")
@RestController
@RequestMapping("/erp/finance-account")
@Validated
public class ErpFinanceAccountController {

    @Resource
    private ErpFinanceAccountService financeAccountService;

    @PostMapping("/create")
    @Operation(summary = "创建账户")
    @PreAuthorize("@ss.hasPermission('erp:finance-account:create')")
    public CommonResult<Long> createFinanceAccount(@Valid @RequestBody ErpFinanceAccountSaveReqVO createReqVO) {
        return success(financeAccountService.createFinanceAccount(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新账户")
    @PreAuthorize("@ss.hasPermission('erp:finance-account:update')")
    public CommonResult<Boolean> updateFinanceAccount(@Valid @RequestBody ErpFinanceAccountSaveReqVO updateReqVO) {
        financeAccountService.updateFinanceAccount(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除账户")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('erp:finance-account:delete')")
    public CommonResult<Boolean> deleteFinanceAccount(@RequestParam("id") Long id) {
        financeAccountService.deleteFinanceAccount(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得账户")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('erp:finance-account:query')")
    public CommonResult<ErpFinanceAccountRespVO> getFinanceAccount(@RequestParam("id") Long id) {
        ErpFinanceAccountDO account = financeAccountService.getFinanceAccount(id);
        return success(ErpFinanceAccountConvert.INSTANCE.convert(account));
    }

    @GetMapping("/page")
    @Operation(summary = "获得账户分页")
    @PreAuthorize("@ss.hasPermission('erp:finance-account:query')")
    public CommonResult<PageResult<ErpFinanceAccountRespVO>> getFinanceAccountPage(@Valid ErpFinanceAccountPageReqVO pageReqVO) {
        PageResult<ErpFinanceAccountDO> pageResult = financeAccountService.getFinanceAccountPage(pageReqVO);
        return success(ErpFinanceAccountConvert.INSTANCE.convertPage(pageResult));
    }

    @GetMapping("/list-all-simple")
    @Operation(summary = "获取账户精简信息列表")
    public CommonResult<List<ErpFinanceAccountRespVO>> getSimpleFinanceAccountList() {
        List<ErpFinanceAccountDO> list = financeAccountService.getFinanceAccountList();
        return success(ErpFinanceAccountConvert.INSTANCE.convertList(list));
    }

    @PutMapping("/update-default-status")
    @Operation(summary = "修改账户默认状态")
    @PreAuthorize("@ss.hasPermission('erp:finance-account:update')")
    public CommonResult<Boolean> updateFinanceAccountDefaultStatus(@RequestParam("id") Long id,
                                                                    @RequestParam("defaultStatus") Boolean defaultStatus) {
        financeAccountService.updateFinanceAccountDefaultStatus(id, defaultStatus);
        return success(true);
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出账户 Excel")
    @PreAuthorize("@ss.hasPermission('erp:finance-account:export')")
    public void exportFinanceAccountExcel(@Valid ErpFinanceAccountPageReqVO pageReqVO,
                                          HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<ErpFinanceAccountDO> list = financeAccountService.getFinanceAccountPage(pageReqVO).getList();
        ExcelUtils.write(response, "账户数据.xls", "数据", ErpFinanceAccountRespVO.class,
                ErpFinanceAccountConvert.INSTANCE.convertList(list));
    }

}
