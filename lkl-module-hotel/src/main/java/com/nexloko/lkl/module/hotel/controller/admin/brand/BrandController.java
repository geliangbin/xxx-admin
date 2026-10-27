package com.nexloko.lkl.module.hotel.controller.admin.brand;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.hotel.controller.admin.brand.vo.BrandPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.brand.vo.BrandRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.brand.vo.BrandSimpleRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.brand.vo.BrandSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.brand.BrandDO;
import com.nexloko.lkl.module.hotel.service.brand.BrandService;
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

import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.EXPORT;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 品牌")
@RestController
@RequestMapping("/hotel/brand")
@Validated
public class BrandController {

    @Resource
    private BrandService brandService;

    @PostMapping("/create")
    @Operation(summary = "创建品牌")
    @PreAuthorize("@ss.hasPermission('hotel:brand:create')")
    public CommonResult<Integer> createBrand(@Valid @RequestBody BrandSaveReqVO createReqVO) {
        return success(brandService.createBrand(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新品牌")
    @PreAuthorize("@ss.hasPermission('hotel:brand:update')")
    public CommonResult<Boolean> updateBrand(@Valid @RequestBody BrandSaveReqVO updateReqVO) {
        brandService.updateBrand(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除品牌")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:brand:delete')")
    public CommonResult<Boolean> deleteBrand(@RequestParam("id") Integer id) {
        brandService.deleteBrand(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除品牌")
                @PreAuthorize("@ss.hasPermission('hotel:brand:delete')")
    public CommonResult<Boolean> deleteBrandList(@RequestParam("ids") List<Integer> ids) {
        brandService.deleteBrandListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得品牌")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('hotel:brand:query')")
    public CommonResult<BrandRespVO> getBrand(@RequestParam("id") Integer id) {
        BrandDO brand = brandService.getBrand(id);
        return success(BeanUtils.toBean(brand, BrandRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得品牌分页")
    @PreAuthorize("@ss.hasPermission('hotel:brand:query')")
    public CommonResult<PageResult<BrandRespVO>> getBrandPage(@Valid BrandPageReqVO pageReqVO) {
        PageResult<BrandDO> pageResult = brandService.getBrandPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, BrandRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出品牌 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:brand:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportBrandExcel(@Valid BrandPageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<BrandDO> list = brandService.getBrandPage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "品牌.xls", "数据", BrandRespVO.class,
                        BeanUtils.toBean(list, BrandRespVO.class));
    }

    @GetMapping("/list")
    @Operation(summary = "获得全局品牌完整列表（品牌管理使用）")
    @PreAuthorize("@ss.hasPermission('hotel:brand:query')")
    public CommonResult<List<BrandRespVO>> getBrandList() {
        List<BrandDO> list = brandService.getBrandList();
        return success(BeanUtils.toBean(list, BrandRespVO.class));
    }

    /** 门店管理仅需要 id/name/status，不暴露品牌的内部维护字段。 */
    @GetMapping("/simple-list")
    @Operation(summary = "获取门店可选择的品牌基础信息")
    @PreAuthorize("@ss.hasPermission('hotel:brand:query') || @ss.hasPermission('hotel:store:create') || @ss.hasPermission('hotel:store:update') || @ss.hasPermission('hotel:store:query')")
    public CommonResult<List<BrandSimpleRespVO>> getBrandSimpleList() {
        return success(BeanUtils.toBean(brandService.getBrandList(), BrandSimpleRespVO.class));
    }

}