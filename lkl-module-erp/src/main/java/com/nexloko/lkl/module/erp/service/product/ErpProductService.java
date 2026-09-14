package com.nexloko.lkl.module.erp.service.product;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.product.vo.ErpProductPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.product.vo.ErpProductSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.product.ErpProductDO;

import javax.validation.Valid;
import java.util.List;

/**
 * ERP 设备 Service 接口
 *
 * @author lkl
 */
public interface ErpProductService {

    /**
     * 创建设备
     */
    Long createProduct(@Valid ErpProductSaveReqVO createReqVO);

    /**
     * 更新设备
     */
    void updateProduct(@Valid ErpProductSaveReqVO updateReqVO);

    /**
     * 删除设备
     */
    void deleteProduct(Long id);

    /**
     * 获得设备
     */
    ErpProductDO getProduct(Long id);

    /**
     * 获得设备分页
     */
    PageResult<ErpProductDO> getProductPage(ErpProductPageReqVO pageReqVO);

    /**
     * 获得设备列表
     */
    List<ErpProductDO> getProductList();

}