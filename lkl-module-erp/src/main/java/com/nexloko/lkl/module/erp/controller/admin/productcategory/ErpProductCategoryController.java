package com.nexloko.lkl.module.erp.controller.admin.productcategory;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.erp.controller.admin.productcategory.vo.ErpProductCategoryRespVO;
import com.nexloko.lkl.module.erp.controller.admin.productcategory.vo.ErpProductCategorySaveReqVO;
import com.nexloko.lkl.module.erp.convert.productcategory.ErpProductCategoryConvert;
import com.nexloko.lkl.module.erp.dal.dataobject.product.ErpProductCategoryDO;
import com.nexloko.lkl.module.erp.service.productcategory.ErpProductCategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - ERP 产品分类")
@RestController
@RequestMapping("/erp/product-category")
@Validated
public class ErpProductCategoryController {

    @Resource
    private ErpProductCategoryService productCategoryService;

    @PostMapping("/create")
    @Operation(summary = "创建产品分类")
    @PreAuthorize("@ss.hasPermission('erp:product-category:create')")
    public CommonResult<Long> createProductCategory(@Valid @RequestBody ErpProductCategorySaveReqVO createReqVO) {
        return success(productCategoryService.createProductCategory(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新产品分类")
    @PreAuthorize("@ss.hasPermission('erp:product-category:update')")
    public CommonResult<Boolean> updateProductCategory(@Valid @RequestBody ErpProductCategorySaveReqVO updateReqVO) {
        productCategoryService.updateProductCategory(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除产品分类")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('erp:product-category:delete')")
    public CommonResult<Boolean> deleteProductCategory(@RequestParam("id") Long id) {
        productCategoryService.deleteProductCategory(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得产品分类")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('erp:product-category:query')")
    public CommonResult<ErpProductCategoryRespVO> getProductCategory(@RequestParam("id") Long id) {
        ErpProductCategoryDO category = productCategoryService.getProductCategory(id);
        return success(ErpProductCategoryConvert.INSTANCE.convert(category));
    }

    @GetMapping("/list")
    @Operation(summary = "获得产品分类列表")
    public CommonResult<List<ErpProductCategoryRespVO>> getProductCategoryList() {
        List<ErpProductCategoryDO> list = productCategoryService.getProductCategoryList();
        return success(ErpProductCategoryConvert.INSTANCE.convertList(list));
    }

    @GetMapping("/simple-list")
    @Operation(summary = "获取产品分类精简信息列表", description = "主要用于前端的下拉选项")
    public CommonResult<List<ErpProductCategoryRespVO>> getSimpleProductCategoryList() {
        List<ErpProductCategoryDO> list = productCategoryService.getProductCategoryList();
        return success(ErpProductCategoryConvert.INSTANCE.convertList(list));
    }

}