package com.nexloko.lkl.module.erp.service.finance.payment;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.finance.payment.vo.ErpFinancePaymentPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.finance.payment.vo.ErpFinancePaymentRespVO;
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

    Long createFinancePayment(@Valid ErpFinancePaymentSaveReqVO createReqVO);

    void updateFinancePayment(@Valid ErpFinancePaymentSaveReqVO updateReqVO);

    void deleteFinancePayment(Long id);

    void auditFinancePayment(Long id);

    ErpFinancePaymentRespVO getFinancePaymentDetail(Long id);

    PageResult<ErpFinancePaymentRespVO> getFinancePaymentDetailPage(ErpFinancePaymentPageReqVO pageReqVO);

    List<ErpFinancePaymentDO> getFinancePaymentList();

}
