package com.nexloko.lkl.module.erp.controller.admin.product;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.erp.controller.admin.product.vo.ErpProductPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.product.vo.ErpProductRespVO;
import com.nexloko.lkl.module.erp.controller.admin.product.vo.ErpProductSaveReqVO;
import com.nexloko.lkl.module.erp.convert.product.ErpProductConvert;
import com.nexloko.lkl.module.erp.dal.dataobject.product.ErpProductDO;
import com.nexloko.lkl.module.erp.service.product.ErpProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import com.nexloko.lkl.module.erp.service.productcategory.ErpProductCategoryService;
import com.nexloko.lkl.module.erp.dal.dataobject.product.ErpProductCategoryDO;
import java.util.Map;
import java.util.stream.Collectors;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.io.IOException;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - ERP 产品")
@RestController
@RequestMapping("/erp/product")
@Validated
public class ErpProductController {

    @Resource
    private ErpProductService productService;

    @Resource
    private ErpProductCategoryService productCategoryService;

    @PostMapping("/create")
    @Operation(summary = "创建产品")
    @PreAuthorize("@ss.hasPermission('erp:product:create')")
    public CommonResult<Long> createProduct(@Valid @RequestBody ErpProductSaveReqVO createReqVO) {
        return success(productService.createProduct(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新产品")
    @PreAuthorize("@ss.hasPermission('erp:product:update')")
    public CommonResult<Boolean> updateProduct(@Valid @RequestBody ErpProductSaveReqVO updateReqVO) {
        productService.updateProduct(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除产品")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('erp:product:delete')")
    public CommonResult<Boolean> deleteProduct(@RequestParam("id") Long id) {
        productService.deleteProduct(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得产品")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('erp:product:query')")
    public CommonResult<ErpProductRespVO> getProduct(@RequestParam("id") Long id) {
        ErpProductDO product = productService.getProduct(id);
        return success(ErpProductConvert.INSTANCE.convert(product));
    }

    @GetMapping("/page")
    @Operation(summary = "获得产品分页")
    @PreAuthorize("@ss.hasPermission('erp:product:query')")
    public CommonResult<PageResult<ErpProductRespVO>> getProductPage(@Valid ErpProductPageReqVO pageReqVO) {
        PageResult<ErpProductDO> pageResult = productService.getProductPage(pageReqVO);
        PageResult<ErpProductRespVO> result = ErpProductConvert.INSTANCE.convertPage(pageResult);
        
        // 填充设备分类名称
        if (result != null && result.getList() != null) {
            List<ErpProductCategoryDO> categoryList = productCategoryService.getProductCategoryList();
            Map<Long, String> categoryMap = categoryList.stream()
                    .collect(Collectors.toMap(ErpProductCategoryDO::getId, ErpProductCategoryDO::getName));
            
            result.getList().forEach(product -> {
                if (product.getCategoryId() != null) {
                    product.setCategoryName(categoryMap.get(product.getCategoryId()));
                }
            });
        }
        
        return success(result);
    }

    @GetMapping(value = {"/list-all-simple", "/simple-list"})
    @Operation(summary = "获取产品精简信息列表")
    public CommonResult<List<ErpProductRespVO>> getSimpleProductList() {
        List<ErpProductDO> list = productService.getProductList();
        return success(ErpProductConvert.INSTANCE.convertList(list));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出产品 Excel")
    @PreAuthorize("@ss.hasPermission('erp:product:export')")
    public void exportProductExcel(@Valid ErpProductPageReqVO pageReqVO,
                                    HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<ErpProductDO> list = productService.getProductPage(pageReqVO).getList();
        ExcelUtils.write(response, "产品数据.xls", "数据", ErpProductRespVO.class,
                ErpProductConvert.INSTANCE.convertList(list));
    }

}