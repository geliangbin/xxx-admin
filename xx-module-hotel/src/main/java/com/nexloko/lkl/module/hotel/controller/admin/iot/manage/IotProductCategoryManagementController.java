package com.nexloko.lkl.module.hotel.controller.admin.iot.manage;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotCategoryPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotCategoryRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotCategorySaveReqVO;
import com.nexloko.lkl.module.hotel.service.iot.manage.IotProductCategoryManagementService;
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
import javax.validation.Valid;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

/**
 * IoT 产品分类管理 Controller
 *
 * 提供产品分类的分页查询、详情查询、
 * 简单列表、新增、修改和删除等接口。
 */
@RestController
@RequestMapping("/iot/product-category")
@Validated
public class IotProductCategoryManagementController {

    @Resource
    private IotProductCategoryManagementService iotProductCategoryManagementService;

    /**
     * 分页查询产品分类
     */
    @GetMapping("/page")
    public CommonResult<PageResult<IotCategoryRespVO>> page(
            @Valid IotCategoryPageReqVO reqVO) {
        return success(iotProductCategoryManagementService.page(reqVO));
    }

    /**
     * 获取产品分类详情
     */
    @GetMapping("/get")
    public CommonResult<IotCategoryRespVO> get(
            @RequestParam Long id) {
        return success(iotProductCategoryManagementService.get(id));
    }

    /**
     * 获取产品分类简单列表
     */
    @GetMapping("/simple-list")
    public CommonResult<List<IotCategoryRespVO>> simpleList() {
        return success(iotProductCategoryManagementService.simple());
    }

    /**
     * 创建产品分类
     */
    @PostMapping("/create")
    @PreAuthorize("@ss.hasAnyPermissions('iot:product-category:create','hotel:device-model:create')")
    public CommonResult<Long> create(
            @Valid @RequestBody IotCategorySaveReqVO reqVO) {
        return success(iotProductCategoryManagementService.create(reqVO));
    }

    /**
     * 更新产品分类
     */
    @PutMapping("/update")
    @PreAuthorize("@ss.hasAnyPermissions('iot:product-category:update','hotel:device-model:update')")
    public CommonResult<Boolean> update(
            @Valid @RequestBody IotCategorySaveReqVO reqVO) {
        iotProductCategoryManagementService.update(reqVO);
        return success(true);
    }

    /**
     * 删除产品分类
     */
    @DeleteMapping("/delete")
    @PreAuthorize("@ss.hasAnyPermissions('iot:product-category:delete','hotel:device-model:delete')")
    public CommonResult<Boolean> delete(
            @RequestParam Long id) {
        iotProductCategoryManagementService.delete(id);
        return success(true);
    }

}
