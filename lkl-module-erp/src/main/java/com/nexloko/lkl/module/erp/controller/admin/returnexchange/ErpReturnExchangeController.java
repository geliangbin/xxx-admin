package com.nexloko.lkl.module.erp.controller.admin.returnexchange;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.excel.core.util.AttachmentExcelUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.erp.controller.admin.returnexchange.vo.ErpReturnExchangePageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.returnexchange.vo.ErpReturnExchangeRespVO;
import com.nexloko.lkl.module.erp.controller.admin.returnexchange.vo.ErpReturnExchangeSaveReqVO;
import com.nexloko.lkl.module.erp.convert.returnexchange.ErpReturnExchangeConvert;
import com.nexloko.lkl.module.erp.dal.dataobject.returnexchange.ErpReturnExchangeDO;
import com.nexloko.lkl.module.erp.service.returnexchange.ErpReturnExchangeService;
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

@Tag(name = "管理后台 - ERP 退换货")
@RestController
@RequestMapping("/erp/return-exchange")
@Validated
public class ErpReturnExchangeController {

    @Resource
    private ErpReturnExchangeService returnExchangeService;

    @PostMapping("/create")
    @Operation(summary = "创建退换货记录")
    @PreAuthorize("@ss.hasPermission('erp:return-exchange:create')")
    public CommonResult<Long> createReturnExchange(@Valid @RequestBody ErpReturnExchangeSaveReqVO createReqVO) {
        return success(returnExchangeService.createReturnExchange(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新退换货记录")
    @PreAuthorize("@ss.hasPermission('erp:return-exchange:update')")
    public CommonResult<Boolean> updateReturnExchange(@Valid @RequestBody ErpReturnExchangeSaveReqVO updateReqVO) {
        returnExchangeService.updateReturnExchange(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除退换货记录")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('erp:return-exchange:delete')")
    public CommonResult<Boolean> deleteReturnExchange(@RequestParam("id") Long id) {
        returnExchangeService.deleteReturnExchange(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得退换货记录")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('erp:return-exchange:query')")
    public CommonResult<ErpReturnExchangeRespVO> getReturnExchange(@RequestParam("id") Long id) {
        ErpReturnExchangeDO returnExchange = returnExchangeService.getReturnExchange(id);
        return success(ErpReturnExchangeConvert.INSTANCE.convert(returnExchange));
    }

    @GetMapping("/page")
    @Operation(summary = "获得退换货记录分页")
    @PreAuthorize("@ss.hasPermission('erp:return-exchange:query')")
    public CommonResult<PageResult<ErpReturnExchangeRespVO>> getReturnExchangePage(
            @Valid ErpReturnExchangePageReqVO pageReqVO) {
        PageResult<ErpReturnExchangeDO> pageResult = returnExchangeService.getReturnExchangePage(pageReqVO);
        return success(ErpReturnExchangeConvert.INSTANCE.convertPage(pageResult));
    }

    @GetMapping("/list-all-simple")
    @Operation(summary = "获取退换货记录精简信息列表")
    public CommonResult<List<ErpReturnExchangeRespVO>> getSimpleReturnExchangeList() {
        List<ErpReturnExchangeDO> list = returnExchangeService.getReturnExchangeList();
        return success(ErpReturnExchangeConvert.INSTANCE.convertList(list));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出退换货记录 Excel")
    @PreAuthorize("@ss.hasPermission('erp:return-exchange:export')")
    public void exportReturnExchangeExcel(@Valid ErpReturnExchangePageReqVO pageReqVO,
            HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<ErpReturnExchangeDO> list = returnExchangeService.getReturnExchangePage(pageReqVO).getList();
        List<ErpReturnExchangeRespVO> voList = ErpReturnExchangeConvert.INSTANCE.convertList(list);
        for (ErpReturnExchangeRespVO vo : voList) {
            List<String> images = AttachmentExcelUtils.filterImages(vo.getAttachments());
            List<String> files = AttachmentExcelUtils.filterFiles(vo.getAttachments());
            vo.setAttachmentImages(images != null ? String.join("\n", images) : null);
            vo.setAttachmentFiles(files != null ? String.join("\n", files) : null);
        }
        ExcelUtils.write(response, "退换货记录数据.xls", "数据", ErpReturnExchangeRespVO.class, voList);
    }

}