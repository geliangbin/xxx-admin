package com.nexloko.lkl.module.erp.service.purchase;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.purchase.vo.ErpPurchasePageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.purchase.vo.ErpPurchaseSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.purchase.ErpPurchaseDO;

import javax.validation.Valid;
import java.util.List;

/**
 * ERP 采购单 Service 接口
 *
 * @author lkl
 */
public interface ErpPurchaseService {

    /**
     * 创建采购单
     */
    Long createPurchase(@Valid ErpPurchaseSaveReqVO createReqVO);

    /**
     * 更新采购单
     */
    void updatePurchase(@Valid ErpPurchaseSaveReqVO updateReqVO);

    /**
     * 删除采购单
     */
    void deletePurchase(Long id);

    /**
     * 获得采购单
     */
    ErpPurchaseDO getPurchase(Long id);

    /**
     * 获得采购单分页
     */
    PageResult<ErpPurchaseDO> getPurchasePage(ErpPurchasePageReqVO pageReqVO);

    /**
     * 获得采购单列表
     */
    List<ErpPurchaseDO> getPurchaseList();

    /**
     * 更新采购单状态
     *
     * @param purchaseId 采购单编号
     * @param status 新状态
     */
    void updatePurchaseStatus(Long purchaseId, Integer status);

}