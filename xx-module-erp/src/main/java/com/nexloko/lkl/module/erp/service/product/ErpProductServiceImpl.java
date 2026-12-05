package com.nexloko.lkl.module.erp.service.product;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.product.vo.ErpProductPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.product.vo.ErpProductSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.product.ErpProductDO;
import com.nexloko.lkl.module.erp.dal.mysql.product.ErpProductMapper;
import com.nexloko.lkl.module.erp.util.ErpStoreContext;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.erp.enums.ErrorCodeConstants.PRODUCT_NOT_EXISTS;

/**
 * ERP 设备 Service 实现类
 *
 * @author lkl
 */
@Service
@Validated
public class ErpProductServiceImpl implements ErpProductService {

    @Resource
    private ErpProductMapper productMapper;

    @Override
    public Long createProduct(ErpProductSaveReqVO createReqVO) {
        ErpProductDO product = ErpProductDO.builder()
                .name(createReqVO.getName())
                .mac(createReqVO.getMac())
                .categoryId(createReqVO.getCategoryId())
                .purchasePrice(createReqVO.getPurchasePrice())
                .salePrice(createReqVO.getSalePrice())
                .status(createReqVO.getStatus())
                .remark(createReqVO.getRemark())
                .storeId(ErpStoreContext.getStoreId())
                .build();
        productMapper.insert(product);
        return product.getId();
    }

    @Override
    public void updateProduct(ErpProductSaveReqVO updateReqVO) {
        validateProductExists(updateReqVO.getId());
        ErpProductDO updateObj = ErpProductDO.builder()
                .id(updateReqVO.getId())
                .name(updateReqVO.getName())
                .mac(updateReqVO.getMac())
                .categoryId(updateReqVO.getCategoryId())
                .purchasePrice(updateReqVO.getPurchasePrice())
                .salePrice(updateReqVO.getSalePrice())
                .status(updateReqVO.getStatus())
                .remark(updateReqVO.getRemark())
                .build();
        productMapper.updateById(updateObj);
    }

    @Override
    public void deleteProduct(Long id) {
        validateProductExists(id);
        productMapper.deleteById(id);
    }

    private void validateProductExists(Long id) {
        if (productMapper.selectById(id) == null) {
            throw exception(PRODUCT_NOT_EXISTS);
        }
    }

    @Override
    public ErpProductDO getProduct(Long id) {
        return productMapper.selectById(id);
    }

    @Override
    public PageResult<ErpProductDO> getProductPage(ErpProductPageReqVO pageReqVO) {
        if (pageReqVO.getStoreId() == null) {
            pageReqVO.setStoreId(ErpStoreContext.getStoreId());
        }
        return productMapper.selectPage(pageReqVO);
    }

    @Override
    public List<ErpProductDO> getProductList() {
        return productMapper.selectListByStoreId(ErpStoreContext.getStoreId());
    }

}