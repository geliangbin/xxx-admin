package com.nexloko.lkl.module.erp.controller.admin.sign;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.excel.core.util.AttachmentExcelUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.erp.controller.admin.sign.vo.ErpSignPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.sign.vo.ErpSignRespVO;
import com.nexloko.lkl.module.erp.controller.admin.sign.vo.ErpSignSaveReqVO;
import com.nexloko.lkl.module.erp.convert.sign.ErpSignConvert;
import com.nexloko.lkl.module.erp.dal.dataobject.sign.ErpSignDO;
import com.nexloko.lkl.module.erp.service.sign.ErpSignService;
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

@Tag(name = "管理后台 - ERP 签收")
@RestController
@RequestMapping("/erp/sign")
@Validated
public class ErpSignController {

    @Resource
    private ErpSignService signService;

    @PostMapping("/create")
    @Operation(summary = "创建签收记录")
    @PreAuthorize("@ss.hasPermission('erp:sign:create')")
    public CommonResult<Long> createSign(@Valid @RequestBody ErpSignSaveReqVO createReqVO) {
        return success(signService.createSign(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新签收记录")
    @PreAuthorize("@ss.hasPermission('erp:sign:update')")
    public CommonResult<Boolean> updateSign(@Valid @RequestBody ErpSignSaveReqVO updateReqVO) {
        signService.updateSign(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除签收记录")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('erp:sign:delete')")
    public CommonResult<Boolean> deleteSign(@RequestParam("id") Long id) {
        signService.deleteSign(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得签收记录")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('erp:sign:query')")
    public CommonResult<ErpSignRespVO> getSign(@RequestParam("id") Long id) {
        ErpSignDO sign = signService.getSign(id);
        return success(ErpSignConvert.INSTANCE.convert(sign));
    }

    @GetMapping("/page")
    @Operation(summary = "获得签收记录分页")
    @PreAuthorize("@ss.hasPermission('erp:sign:query')")
    public CommonResult<PageResult<ErpSignRespVO>> getSignPage(@Valid ErpSignPageReqVO pageReqVO) {
        PageResult<ErpSignDO> pageResult = signService.getSignPage(pageReqVO);
        return success(ErpSignConvert.INSTANCE.convertPage(pageResult));
    }

    @GetMapping("/list-all-simple")
    @Operation(summary = "获取签收记录精简信息列表")
    public CommonResult<List<ErpSignRespVO>> getSimpleSignList() {
        List<ErpSignDO> list = signService.getSignList();
        return success(ErpSignConvert.INSTANCE.convertList(list));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出签收记录 Excel")
    @PreAuthorize("@ss.hasPermission('erp:sign:export')")
    public void exportSignExcel(@Valid ErpSignPageReqVO pageReqVO,
            HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<ErpSignDO> list = signService.getSignPage(pageReqVO).getList();
        List<ErpSignRespVO> voList = ErpSignConvert.INSTANCE.convertList(list);
        for (ErpSignRespVO vo : voList) {
            List<String> images = AttachmentExcelUtils.filterImages(vo.getAttachments());
            List<String> files = AttachmentExcelUtils.filterFiles(vo.getAttachments());
            vo.setAttachmentImages(images != null ? String.join("\n", images) : null);
            vo.setAttachmentFiles(files != null ? String.join("\n", files) : null);
        }
        ExcelUtils.write(response, "签收记录数据.xls", "数据", ErpSignRespVO.class, voList);
    }

}