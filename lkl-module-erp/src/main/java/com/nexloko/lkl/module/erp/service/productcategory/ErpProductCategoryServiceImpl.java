package com.nexloko.lkl.module.erp.service.productcategory;

import com.nexloko.lkl.module.erp.controller.admin.productcategory.vo.ErpProductCategorySaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.product.ErpProductCategoryDO;
import com.nexloko.lkl.module.erp.dal.mysql.product.ErpProductCategoryMapper;
import com.nexloko.lkl.module.erp.util.ErpStoreContext;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.erp.enums.ErrorCodeConstants.PRODUCT_CATEGORY_NOT_EXISTS;

/**
 * ERP 设备分类 Service 实现类
 *
 * @author lkl
 */
@Service
@Validated
public class ErpProductCategoryServiceImpl implements ErpProductCategoryService {

    @Resource
    private ErpProductCategoryMapper productCategoryMapper;

    @Override
    public Long createProductCategory(ErpProductCategorySaveReqVO createReqVO) {
        ErpProductCategoryDO category = ErpProductCategoryDO.builder()
                .name(createReqVO.getName())
                .parentId(createReqVO.getParentId())
                .sort(createReqVO.getSort())
                .status(createReqVO.getStatus())
                .storeId(ErpStoreContext.getStoreId())
                .build();
        productCategoryMapper.insert(category);
        return category.getId();
    }

    @Override
    public void updateProductCategory(ErpProductCategorySaveReqVO updateReqVO) {
        validateProductCategoryExists(updateReqVO.getId());
        ErpProductCategoryDO updateObj = ErpProductCategoryDO.builder()
                .id(updateReqVO.getId())
                .name(updateReqVO.getName())
                .parentId(updateReqVO.getParentId())
                .sort(updateReqVO.getSort())
                .status(updateReqVO.getStatus())
                .build();
        productCategoryMapper.updateById(updateObj);
    }

    @Override
    public void deleteProductCategory(Long id) {
        validateProductCategoryExists(id);
        productCategoryMapper.deleteById(id);
    }

    private void validateProductCategoryExists(Long id) {
        if (productCategoryMapper.selectById(id) == null) {
            throw exception(PRODUCT_CATEGORY_NOT_EXISTS);
        }
    }

    @Override
    public ErpProductCategoryDO getProductCategory(Long id) {
        return productCategoryMapper.selectById(id);
    }

    @Override
    public List<ErpProductCategoryDO> getProductCategoryList() {
        return productCategoryMapper.selectListByStoreId(ErpStoreContext.getStoreId());
    }

}