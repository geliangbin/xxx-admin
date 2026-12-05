package com.nexloko.lkl.module.hotel.controller.admin.evaluate;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo.EvaluatePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo.EvaluateRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo.EvaluateSaveReqVO;
import com.nexloko.lkl.module.hotel.service.evaluate.EvaluateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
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

@Tag(name = "管理后台 - 酒店评价")
@RestController
@RequestMapping("/hotel/evaluate")
@Validated
public class EvaluateController {

    @Resource
    private EvaluateService evaluateService;

    @PostMapping("/create")
    @Operation(summary = "创建酒店评价")
    @PreAuthorize("@ss.hasPermission('hotel:evaluate:create')")
    public CommonResult<Long> createEvaluate(@Valid @RequestBody EvaluateSaveReqVO createReqVO) {
        return success(evaluateService.createEvaluate(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新酒店评价")
    @PreAuthorize("@ss.hasPermission('hotel:evaluate:update')")
    public CommonResult<Boolean> updateEvaluate(@Valid @RequestBody EvaluateSaveReqVO updateReqVO) {
        evaluateService.updateEvaluate(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除酒店评价")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:evaluate:delete')")
    public CommonResult<Boolean> deleteEvaluate(@RequestParam("id") Long id) {
        evaluateService.deleteEvaluate(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除酒店评价")
    @PreAuthorize("@ss.hasPermission('hotel:evaluate:delete')")
    public CommonResult<Boolean> deleteEvaluateList(@RequestParam("ids") List<Long> ids) {
        evaluateService.deleteEvaluateListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得酒店评价详情")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('hotel:evaluate:query')")
    public CommonResult<EvaluateRespVO> getEvaluate(@RequestParam("id") Long id) {
        return success(evaluateService.getEvaluateDetail(id));
    }

    @GetMapping("/page")
    @Operation(summary = "获得酒店评价分页")
    @PreAuthorize("@ss.hasPermission('hotel:evaluate:query')")
    public CommonResult<PageResult<EvaluateRespVO>> getEvaluatePage(@Valid EvaluatePageReqVO pageReqVO) {
        return success(evaluateService.getEvaluatePage(pageReqVO));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出酒店评价 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:evaluate:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportEvaluateExcel(@Valid EvaluatePageReqVO pageReqVO,
                                    HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<EvaluateRespVO> list = evaluateService.getEvaluatePage(pageReqVO).getList();
        ExcelUtils.write(response, "酒店评价.xls", "数据", EvaluateRespVO.class, list);
    }
}
