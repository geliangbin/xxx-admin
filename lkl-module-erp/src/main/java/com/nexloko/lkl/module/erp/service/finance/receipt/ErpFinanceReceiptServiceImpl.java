package com.nexloko.lkl.module.erp.service.finance.receipt;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.finance.receipt.vo.ErpFinanceReceiptPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.finance.receipt.vo.ErpFinanceReceiptSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.finance.receipt.ErpFinanceReceiptDO;
import com.nexloko.lkl.module.erp.dal.mysql.finance.receipt.ErpFinanceReceiptMapper;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.erp.enums.ErrorCodeConstants.FINANCE_RECEIPT_NOT_EXISTS;

/**
 * ERP 收款单 Service 实现类
 *
 * @author lkl
 */
@Service
@Validated
public class ErpFinanceReceiptServiceImpl implements ErpFinanceReceiptService {

    @Resource
    private ErpFinanceReceiptMapper financeReceiptMapper;

    @Override
    public Long createFinanceReceipt(ErpFinanceReceiptSaveReqVO createReqVO) {
        ErpFinanceReceiptDO receipt = ErpFinanceReceiptDO.builder()
                .customerId(createReqVO.getCustomerId())
                .accountId(createReqVO.getAccountId())
                .receiptDate(createReqVO.getReceiptDate())
                .price(createReqVO.getPrice())
                .remark(createReqVO.getRemark())
                .status(0)
                .build();
        financeReceiptMapper.insert(receipt);
        return receipt.getId();
    }

    @Override
    public void updateFinanceReceipt(ErpFinanceReceiptSaveReqVO updateReqVO) {
        validateFinanceReceiptExists(updateReqVO.getId());
        ErpFinanceReceiptDO updateObj = ErpFinanceReceiptDO.builder()
                .id(updateReqVO.getId())
                .customerId(updateReqVO.getCustomerId())
                .accountId(updateReqVO.getAccountId())
                .receiptDate(updateReqVO.getReceiptDate())
                .price(updateReqVO.getPrice())
                .remark(updateReqVO.getRemark())
                .build();
        financeReceiptMapper.updateById(updateObj);
    }

    @Override
    public void deleteFinanceReceipt(Long id) {
        validateFinanceReceiptExists(id);
        financeReceiptMapper.deleteById(id);
    }

    private void validateFinanceReceiptExists(Long id) {
        if (financeReceiptMapper.selectById(id) == null) {
            throw exception(FINANCE_RECEIPT_NOT_EXISTS);
        }
    }

    @Override
    public ErpFinanceReceiptDO getFinanceReceipt(Long id) {
        return financeReceiptMapper.selectById(id);
    }

    @Override
    public PageResult<ErpFinanceReceiptDO> getFinanceReceiptPage(ErpFinanceReceiptPageReqVO pageReqVO) {
        return financeReceiptMapper.selectPage(pageReqVO);
    }

    @Override
    public List<ErpFinanceReceiptDO> getFinanceReceiptList() {
        return financeReceiptMapper.selectList();
    }

}
