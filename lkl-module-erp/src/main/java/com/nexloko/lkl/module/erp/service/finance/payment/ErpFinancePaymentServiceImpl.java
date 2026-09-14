package com.nexloko.lkl.module.erp.service.finance.payment;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.finance.payment.vo.ErpFinancePaymentPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.finance.payment.vo.ErpFinancePaymentSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.finance.payment.ErpFinancePaymentDO;
import com.nexloko.lkl.module.erp.dal.mysql.finance.payment.ErpFinancePaymentMapper;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.erp.enums.ErrorCodeConstants.FINANCE_PAYMENT_NOT_EXISTS;

/**
 * ERP 付款单 Service 实现类
 *
 * @author lkl
 */
@Service
@Validated
public class ErpFinancePaymentServiceImpl implements ErpFinancePaymentService {

    @Resource
    private ErpFinancePaymentMapper financePaymentMapper;

    @Override
    public Long createFinancePayment(ErpFinancePaymentSaveReqVO createReqVO) {
        ErpFinancePaymentDO payment = ErpFinancePaymentDO.builder()
                .supplierId(createReqVO.getSupplierId())
                .accountId(createReqVO.getAccountId())
                .paymentDate(createReqVO.getPaymentDate())
                .price(createReqVO.getPrice())
                .remark(createReqVO.getRemark())
                .status(0)
                .build();
        financePaymentMapper.insert(payment);
        return payment.getId();
    }

    @Override
    public void updateFinancePayment(ErpFinancePaymentSaveReqVO updateReqVO) {
        validateFinancePaymentExists(updateReqVO.getId());
        ErpFinancePaymentDO updateObj = ErpFinancePaymentDO.builder()
                .id(updateReqVO.getId())
                .supplierId(updateReqVO.getSupplierId())
                .accountId(updateReqVO.getAccountId())
                .paymentDate(updateReqVO.getPaymentDate())
                .price(updateReqVO.getPrice())
                .remark(updateReqVO.getRemark())
                .build();
        financePaymentMapper.updateById(updateObj);
    }

    @Override
    public void deleteFinancePayment(Long id) {
        validateFinancePaymentExists(id);
        financePaymentMapper.deleteById(id);
    }

    private void validateFinancePaymentExists(Long id) {
        if (financePaymentMapper.selectById(id) == null) {
            throw exception(FINANCE_PAYMENT_NOT_EXISTS);
        }
    }

    @Override
    public ErpFinancePaymentDO getFinancePayment(Long id) {
        return financePaymentMapper.selectById(id);
    }

    @Override
    public PageResult<ErpFinancePaymentDO> getFinancePaymentPage(ErpFinancePaymentPageReqVO pageReqVO) {
        return financePaymentMapper.selectPage(pageReqVO);
    }

    @Override
    public List<ErpFinancePaymentDO> getFinancePaymentList() {
        return financePaymentMapper.selectList();
    }

}
