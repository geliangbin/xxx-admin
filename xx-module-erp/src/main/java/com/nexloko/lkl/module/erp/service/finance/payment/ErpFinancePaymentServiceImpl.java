package com.nexloko.lkl.module.erp.service.finance.payment;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.finance.payment.vo.ErpFinancePaymentPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.finance.payment.vo.ErpFinancePaymentRespVO;
import com.nexloko.lkl.module.erp.controller.admin.finance.payment.vo.ErpFinancePaymentSaveReqVO;
import com.nexloko.lkl.module.erp.convert.finance.payment.ErpFinancePaymentConvert;
import com.nexloko.lkl.module.erp.dal.dataobject.factory.ErpFactoryDO;
import com.nexloko.lkl.module.erp.dal.dataobject.finance.account.ErpFinanceAccountDO;
import com.nexloko.lkl.module.erp.dal.dataobject.finance.payment.ErpFinancePaymentDO;
import com.nexloko.lkl.module.erp.dal.mysql.factory.ErpFactoryMapper;
import com.nexloko.lkl.module.erp.dal.mysql.finance.account.ErpFinanceAccountMapper;
import com.nexloko.lkl.module.erp.dal.mysql.finance.payment.ErpFinancePaymentMapper;
import com.nexloko.lkl.module.erp.util.ErpStoreContext;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.erp.enums.ErrorCodeConstants.FINANCE_PAYMENT_NOT_EXISTS;
import static com.nexloko.lkl.module.erp.enums.ErrorCodeConstants.FINANCE_PAYMENT_AUDITED;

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
    @Resource
    private ErpFactoryMapper factoryMapper;
    @Resource
    private ErpFinanceAccountMapper financeAccountMapper;

    @Override
    public Long createFinancePayment(ErpFinancePaymentSaveReqVO createReqVO) {
        ErpFinancePaymentDO payment = ErpFinancePaymentDO.builder()
                .no(generatePaymentNo())
                .supplierId(createReqVO.getSupplierId())
                .purchaseId(createReqVO.getPurchaseId())
                .purchaseNo(createReqVO.getPurchaseNo())
                .storeId(ErpStoreContext.getStoreId())
                .accountId(createReqVO.getAccountId())
                .paymentDate(createReqVO.getPaymentDate())
                .price(createReqVO.getPrice())
                .remark(createReqVO.getRemark())
                .attachments(createReqVO.getAttachments())
                .status(0)
                .build();
        financePaymentMapper.insert(payment);
        return payment.getId();
    }

    @Override
    public void auditFinancePayment(Long id) {
        validateFinancePaymentExists(id);
        ErpFinancePaymentDO updateObj = ErpFinancePaymentDO.builder()
                .id(id)
                .status(1)
                .build();
        financePaymentMapper.updateById(updateObj);
    }

    private String generatePaymentNo() {
        return "FK" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"))
                + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }

    @Override
    public void updateFinancePayment(ErpFinancePaymentSaveReqVO updateReqVO) {
        validateFinancePaymentExists(updateReqVO.getId());
        ErpFinancePaymentDO existing = financePaymentMapper.selectById(updateReqVO.getId());
        if (existing != null && existing.getStatus() != null && existing.getStatus() == 1) {
            throw exception(FINANCE_PAYMENT_AUDITED);
        }
        ErpFinancePaymentDO updateObj = ErpFinancePaymentDO.builder()
                .id(updateReqVO.getId())
                .supplierId(updateReqVO.getSupplierId())
                .purchaseId(updateReqVO.getPurchaseId())
                .purchaseNo(updateReqVO.getPurchaseNo())
                .accountId(updateReqVO.getAccountId())
                .paymentDate(updateReqVO.getPaymentDate())
                .price(updateReqVO.getPrice())
                .remark(updateReqVO.getRemark())
                .attachments(updateReqVO.getAttachments())
                .build();
        financePaymentMapper.updateById(updateObj);
    }

    @Override
    public void deleteFinancePayment(Long id) {
        validateFinancePaymentExists(id);
        ErpFinancePaymentDO existing = financePaymentMapper.selectById(id);
        if (existing != null && existing.getStatus() != null && existing.getStatus() == 1) {
            throw exception(FINANCE_PAYMENT_AUDITED);
        }
        financePaymentMapper.deleteById(id);
    }

    private void validateFinancePaymentExists(Long id) {
        if (financePaymentMapper.selectById(id) == null) {
            throw exception(FINANCE_PAYMENT_NOT_EXISTS);
        }
    }

    @Override
    public ErpFinancePaymentRespVO getFinancePaymentDetail(Long id) {
        ErpFinancePaymentDO payment = financePaymentMapper.selectById(id);
        if (payment == null) {
            return null;
        }
        ErpFinancePaymentRespVO respVO = ErpFinancePaymentConvert.INSTANCE.convert(payment);
        fillRelationNames(Collections.singletonList(respVO));
        return respVO;
    }

    @Override
    public PageResult<ErpFinancePaymentRespVO> getFinancePaymentDetailPage(ErpFinancePaymentPageReqVO pageReqVO) {
        if (pageReqVO.getStoreId() == null) {
            pageReqVO.setStoreId(ErpStoreContext.getStoreId());
        }
        PageResult<ErpFinancePaymentDO> pageResult = financePaymentMapper.selectPage(pageReqVO);
        List<ErpFinancePaymentRespVO> respList = ErpFinancePaymentConvert.INSTANCE.convertList(pageResult.getList());
        fillRelationNames(respList);
        return new PageResult<>(respList, pageResult.getTotal());
    }

    private void fillRelationNames(List<ErpFinancePaymentRespVO> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        List<Long> factoryIds = list.stream().map(ErpFinancePaymentRespVO::getSupplierId)
                .filter(id -> id != null).distinct().collect(Collectors.toList());
        Map<Long, String> factoryMap = factoryIds.isEmpty() ? Collections.emptyMap()
                : factoryMapper.selectBatchIds(factoryIds).stream()
                .collect(Collectors.toMap(ErpFactoryDO::getId, ErpFactoryDO::getName));
        List<Long> accountIds = list.stream().map(ErpFinancePaymentRespVO::getAccountId)
                .filter(id -> id != null).distinct().collect(Collectors.toList());
        Map<Long, String> accountMap = accountIds.isEmpty() ? Collections.emptyMap()
                : financeAccountMapper.selectBatchIds(accountIds).stream()
                .collect(Collectors.toMap(ErpFinanceAccountDO::getId, ErpFinanceAccountDO::getName));
        for (ErpFinancePaymentRespVO vo : list) {
            if (vo.getSupplierId() != null) {
                vo.setSupplierName(factoryMap.get(vo.getSupplierId()));
            }
            if (vo.getAccountId() != null) {
                vo.setAccountName(accountMap.get(vo.getAccountId()));
            }
        }
    }

    @Override
    public List<ErpFinancePaymentDO> getFinancePaymentList() {
        return financePaymentMapper.selectListByStoreId(ErpStoreContext.getStoreId());
    }

}
