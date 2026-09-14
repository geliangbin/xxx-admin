package com.nexloko.lkl.module.erp.service.productcategory;

import com.nexloko.lkl.module.erp.controller.admin.productcategory.vo.ErpProductCategorySaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.product.ErpProductCategoryDO;

import javax.validation.Valid;
import java.util.List;

/**
 * ERP 设备分类 Service 接口
 *
 * @author lkl
 */
public interface ErpProductCategoryService {

    /**
     * 创建设备分类
     */
    Long createProductCategory(@Valid ErpProductCategorySaveReqVO createReqVO);

    /**
     * 更新设备分类
     */
    void updateProductCategory(@Valid ErpProductCategorySaveReqVO updateReqVO);

    /**
     * 删除设备分类
     */
    void deleteProductCategory(Long id);

    /**
     * 获得设备分类
     */
    ErpProductCategoryDO getProductCategory(Long id);

    /**
     * 获得设备分类列表
     */
    List<ErpProductCategoryDO> getProductCategoryList();

}