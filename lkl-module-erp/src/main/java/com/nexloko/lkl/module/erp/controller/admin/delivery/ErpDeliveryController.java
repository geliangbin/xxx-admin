package com.nexloko.lkl.module.erp.controller.admin.delivery;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.excel.core.util.AttachmentExcelUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.erp.controller.admin.delivery.vo.ErpDeliveryPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.delivery.vo.ErpDeliveryRespVO;
import com.nexloko.lkl.module.erp.controller.admin.delivery.vo.ErpDeliverySaveReqVO;
import com.nexloko.lkl.module.erp.convert.delivery.ErpDeliveryConvert;
import com.nexloko.lkl.module.erp.dal.dataobject.delivery.ErpDeliveryDO;
import com.nexloko.lkl.module.erp.service.delivery.ErpDeliveryService;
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

@Tag(name = "管理后台 - ERP 发货")
@RestController
@RequestMapping("/erp/delivery")
@Validated
public class ErpDeliveryController {

    @Resource
    private ErpDeliveryService deliveryService;

    @PostMapping("/create")
    @Operation(summary = "创建发货单")
    @PreAuthorize("@ss.hasPermission('erp:delivery:create')")
    public CommonResult<Long> createDelivery(@Valid @RequestBody ErpDeliverySaveReqVO createReqVO) {
        return success(deliveryService.createDelivery(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新发货单")
    @PreAuthorize("@ss.hasPermission('erp:delivery:update')")
    public CommonResult<Boolean> updateDelivery(@Valid @RequestBody ErpDeliverySaveReqVO updateReqVO) {
        deliveryService.updateDelivery(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除发货单")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('erp:delivery:delete')")
    public CommonResult<Boolean> deleteDelivery(@RequestParam("id") Long id) {
        deliveryService.deleteDelivery(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得发货单")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('erp:delivery:query')")
    public CommonResult<ErpDeliveryRespVO> getDelivery(@RequestParam("id") Long id) {
        ErpDeliveryDO delivery = deliveryService.getDelivery(id);
        return success(ErpDeliveryConvert.INSTANCE.convert(delivery));
    }

    @GetMapping("/page")
    @Operation(summary = "获得发货单分页")
    @PreAuthorize("@ss.hasPermission('erp:delivery:query')")
    public CommonResult<PageResult<ErpDeliveryRespVO>> getDeliveryPage(@Valid ErpDeliveryPageReqVO pageReqVO) {
        PageResult<ErpDeliveryDO> pageResult = deliveryService.getDeliveryPage(pageReqVO);
        return success(ErpDeliveryConvert.INSTANCE.convertPage(pageResult));
    }

    @GetMapping("/list-all-simple")
    @Operation(summary = "获取发货单精简信息列表")
    public CommonResult<List<ErpDeliveryRespVO>> getSimpleDeliveryList() {
        List<ErpDeliveryDO> list = deliveryService.getDeliveryList();
        return success(ErpDeliveryConvert.INSTANCE.convertList(list));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出发货单 Excel")
    @PreAuthorize("@ss.hasPermission('erp:delivery:export')")
    public void exportDeliveryExcel(@Valid ErpDeliveryPageReqVO pageReqVO,
            HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<ErpDeliveryDO> list = deliveryService.getDeliveryPage(pageReqVO).getList();
        List<ErpDeliveryRespVO> voList = ErpDeliveryConvert.INSTANCE.convertList(list);
        for (ErpDeliveryRespVO vo : voList) {
            List<String> images = AttachmentExcelUtils.filterImages(vo.getAttachments());
            List<String> files = AttachmentExcelUtils.filterFiles(vo.getAttachments());
            vo.setAttachmentImages(images != null ? String.join("\n", images) : null);
            vo.setAttachmentFiles(files != null ? String.join("\n", files) : null);
        }
        ExcelUtils.write(response, "发货单数据.xls", "数据", ErpDeliveryRespVO.class, voList);
    }

}