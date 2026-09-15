package com.nexloko.lkl.module.erp.service.finance.receipt;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.finance.receipt.vo.ErpFinanceReceiptPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.finance.receipt.vo.ErpFinanceReceiptRespVO;
import com.nexloko.lkl.module.erp.controller.admin.finance.receipt.vo.ErpFinanceReceiptSaveReqVO;
import com.nexloko.lkl.module.erp.convert.finance.receipt.ErpFinanceReceiptConvert;
import com.nexloko.lkl.module.erp.dal.dataobject.customer.ErpCustomerDO;
import com.nexloko.lkl.module.erp.dal.dataobject.finance.account.ErpFinanceAccountDO;
import com.nexloko.lkl.module.erp.dal.dataobject.finance.receipt.ErpFinanceReceiptDO;
import com.nexloko.lkl.module.erp.dal.mysql.customer.ErpCustomerMapper;
import com.nexloko.lkl.module.erp.dal.mysql.finance.account.ErpFinanceAccountMapper;
import com.nexloko.lkl.module.erp.dal.mysql.finance.receipt.ErpFinanceReceiptMapper;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.erp.enums.ErrorCodeConstants.FINANCE_RECEIPT_NOT_EXISTS;
import static com.nexloko.lkl.module.erp.enums.ErrorCodeConstants.FINANCE_RECEIPT_AUDITED;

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
    @Resource
    private ErpCustomerMapper customerMapper;
    @Resource
    private ErpFinanceAccountMapper financeAccountMapper;

    @Override
    public Long createFinanceReceipt(ErpFinanceReceiptSaveReqVO createReqVO) {
        ErpFinanceReceiptDO receipt = ErpFinanceReceiptDO.builder()
                .no(generateReceiptNo())
                .customerId(createReqVO.getCustomerId())
                .orderId(createReqVO.getOrderId())
                .orderNo(createReqVO.getOrderNo())
                .accountId(createReqVO.getAccountId())
                .receiptDate(createReqVO.getReceiptDate())
                .price(createReqVO.getPrice())
                .remark(createReqVO.getRemark())
                .attachments(createReqVO.getAttachments())
                .status(0)
                .build();
        financeReceiptMapper.insert(receipt);
        return receipt.getId();
    }

    @Override
    public void auditFinanceReceipt(Long id) {
        validateFinanceReceiptExists(id);
        ErpFinanceReceiptDO updateObj = ErpFinanceReceiptDO.builder()
                .id(id)
                .status(1)
                .build();
        financeReceiptMapper.updateById(updateObj);
    }

    private String generateReceiptNo() {
        return "SK" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"))
                + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }

    @Override
    public void updateFinanceReceipt(ErpFinanceReceiptSaveReqVO updateReqVO) {
        validateFinanceReceiptExists(updateReqVO.getId());
        ErpFinanceReceiptDO existing = financeReceiptMapper.selectById(updateReqVO.getId());
        if (existing != null && existing.getStatus() != null && existing.getStatus() == 1) {
            throw exception(FINANCE_RECEIPT_AUDITED);
        }
        ErpFinanceReceiptDO updateObj = ErpFinanceReceiptDO.builder()
                .id(updateReqVO.getId())
                .customerId(updateReqVO.getCustomerId())
                .orderId(updateReqVO.getOrderId())
                .orderNo(updateReqVO.getOrderNo())
                .accountId(updateReqVO.getAccountId())
                .receiptDate(updateReqVO.getReceiptDate())
                .price(updateReqVO.getPrice())
                .remark(updateReqVO.getRemark())
                .attachments(updateReqVO.getAttachments())
                .build();
        financeReceiptMapper.updateById(updateObj);
    }

    @Override
    public void deleteFinanceReceipt(Long id) {
        validateFinanceReceiptExists(id);
        ErpFinanceReceiptDO existing = financeReceiptMapper.selectById(id);
        if (existing != null && existing.getStatus() != null && existing.getStatus() == 1) {
            throw exception(FINANCE_RECEIPT_AUDITED);
        }
        financeReceiptMapper.deleteById(id);
    }

    private void validateFinanceReceiptExists(Long id) {
        if (financeReceiptMapper.selectById(id) == null) {
            throw exception(FINANCE_RECEIPT_NOT_EXISTS);
        }
    }

    @Override
    public ErpFinanceReceiptRespVO getFinanceReceiptDetail(Long id) {
        ErpFinanceReceiptDO receipt = financeReceiptMapper.selectById(id);
        if (receipt == null) {
            return null;
        }
        ErpFinanceReceiptRespVO respVO = ErpFinanceReceiptConvert.INSTANCE.convert(receipt);
        fillRelationNames(Collections.singletonList(respVO));
        return respVO;
    }

    @Override
    public PageResult<ErpFinanceReceiptRespVO> getFinanceReceiptDetailPage(ErpFinanceReceiptPageReqVO pageReqVO) {
        PageResult<ErpFinanceReceiptDO> pageResult = financeReceiptMapper.selectPage(pageReqVO);
        List<ErpFinanceReceiptRespVO> respList = ErpFinanceReceiptConvert.INSTANCE.convertList(pageResult.getList());
        fillRelationNames(respList);
        return new PageResult<>(respList, pageResult.getTotal());
    }

    private void fillRelationNames(List<ErpFinanceReceiptRespVO> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        List<Long> customerIds = list.stream().map(ErpFinanceReceiptRespVO::getCustomerId)
                .filter(id -> id != null).distinct().collect(Collectors.toList());
        Map<Long, String> customerMap = customerIds.isEmpty() ? Collections.emptyMap()
                : customerMapper.selectBatchIds(customerIds).stream()
                .collect(Collectors.toMap(ErpCustomerDO::getId, ErpCustomerDO::getName));
        List<Long> accountIds = list.stream().map(ErpFinanceReceiptRespVO::getAccountId)
                .filter(id -> id != null).distinct().collect(Collectors.toList());
        Map<Long, String> accountMap = accountIds.isEmpty() ? Collections.emptyMap()
                : financeAccountMapper.selectBatchIds(accountIds).stream()
                .collect(Collectors.toMap(ErpFinanceAccountDO::getId, ErpFinanceAccountDO::getName));
        for (ErpFinanceReceiptRespVO vo : list) {
            if (vo.getCustomerId() != null) {
                vo.setCustomerName(customerMap.get(vo.getCustomerId()));
            }
            if (vo.getAccountId() != null) {
                vo.setAccountName(accountMap.get(vo.getAccountId()));
            }
        }
    }

    @Override
    public List<ErpFinanceReceiptDO> getFinanceReceiptList() {
        return financeReceiptMapper.selectList();
    }

}
