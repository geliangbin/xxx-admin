package com.nexloko.lkl.module.erp.service.supplier;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.supplier.vo.ErpSupplierPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.supplier.vo.ErpSupplierSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.supplier.ErpSupplierDO;

import javax.validation.Valid;
import java.util.List;

/**
 * ERP 供应商 Service 接口
 *
 * @author lkl
 */
public interface ErpSupplierService {

    /**
     * 创建供应商
     */
    Long createSupplier(@Valid ErpSupplierSaveReqVO createReqVO);

    /**
     * 更新供应商
     */
    void updateSupplier(@Valid ErpSupplierSaveReqVO updateReqVO);

    /**
     * 删除供应商
     */
    void deleteSupplier(Long id);

    /**
     * 获得供应商
     */
    ErpSupplierDO getSupplier(Long id);

    /**
     * 获得供应商分页
     */
    PageResult<ErpSupplierDO> getSupplierPage(ErpSupplierPageReqVO pageReqVO);

    /**
     * 获得供应商列表
     */
    List<ErpSupplierDO> getSupplierList();

}