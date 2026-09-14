package com.nexloko.lkl.module.erp.service.finance.payment;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.finance.payment.vo.ErpFinancePaymentPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.finance.payment.vo.ErpFinancePaymentSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.finance.payment.ErpFinancePaymentDO;

import javax.validation.Valid;
import java.util.List;

/**
 * ERP 付款单 Service 接口
 *
 * @author lkl
 */
public interface ErpFinancePaymentService {

    /**
     * 创建付款单
     */
    Long createFinancePayment(@Valid ErpFinancePaymentSaveReqVO createReqVO);

    /**
     * 更新付款单
     */
    void updateFinancePayment(@Valid ErpFinancePaymentSaveReqVO updateReqVO);

    /**
     * 删除付款单
     */
    void deleteFinancePayment(Long id);

    /**
     * 获得付款单
     */
    ErpFinancePaymentDO getFinancePayment(Long id);

    /**
     * 获得付款单分页
     */
    PageResult<ErpFinancePaymentDO> getFinancePaymentPage(ErpFinancePaymentPageReqVO pageReqVO);

    /**
     * 获得付款单列表
     */
    List<ErpFinancePaymentDO> getFinancePaymentList();

}
