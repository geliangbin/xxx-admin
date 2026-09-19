package com.nexloko.lkl.module.erp.service.expense;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.expense.vo.ErpExpensePageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.expense.vo.ErpExpenseSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.expense.ErpExpenseDO;
import com.nexloko.lkl.module.erp.dal.mysql.expense.ErpExpenseMapper;
import com.nexloko.lkl.module.erp.dal.dataobject.order.ErpOrderDO;
import com.nexloko.lkl.module.erp.dal.mysql.order.ErpOrderMapper;
import com.nexloko.lkl.module.erp.util.ErpStoreContext;
import org.springframework.stereotype.Service;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.erp.enums.ErrorCodeConstants.EXPENSE_NOT_EXISTS;

/**
 * ERP 费用记录 Service 实现类
 *
 * @author lkl
 */
@Service
@Validated
public class ErpExpenseServiceImpl implements ErpExpenseService {

    @Resource
    private ErpExpenseMapper expenseMapper;

    @Resource
    private ErpOrderMapper orderMapper;

    @Override
    public Long createExpense(ErpExpenseSaveReqVO createReqVO) {
        ErpExpenseDO expense = ErpExpenseDO.builder()
                .orderId(createReqVO.getOrderId())
                .orderNo(createReqVO.getOrderNo())
                .storeId(ErpStoreContext.getStoreId())
                .expenseType(createReqVO.getExpenseType())
                .amount(createReqVO.getAmount())
                .expenseDate(createReqVO.getExpenseDate())
                .description(createReqVO.getDescription())
                .remark(createReqVO.getRemark())
                .attachments(createReqVO.getAttachments())
                .build();
        expenseMapper.insert(expense);
        return expense.getId();
    }

    @Override
    public void updateExpense(ErpExpenseSaveReqVO updateReqVO) {
        validateExpenseExists(updateReqVO.getId());
        ErpExpenseDO updateObj = ErpExpenseDO.builder()
                .id(updateReqVO.getId())
                .orderId(updateReqVO.getOrderId())
                .orderNo(updateReqVO.getOrderNo())
                .expenseType(updateReqVO.getExpenseType())
                .amount(updateReqVO.getAmount())
                .expenseDate(updateReqVO.getExpenseDate())
                .description(updateReqVO.getDescription())
                .remark(updateReqVO.getRemark())
                .attachments(updateReqVO.getAttachments())
                .build();
        expenseMapper.updateById(updateObj);
    }

    @Override
    public void deleteExpense(Long id) {
        validateExpenseExists(id);
        expenseMapper.deleteById(id);
    }

    private void validateExpenseExists(Long id) {
        if (expenseMapper.selectById(id) == null) {
            throw exception(EXPENSE_NOT_EXISTS);
        }
    }

    @Override
    public ErpExpenseDO getExpense(Long id) {
        return expenseMapper.selectById(id);
    }

    @Override
    public PageResult<ErpExpenseDO> getExpensePage(ErpExpensePageReqVO pageReqVO) {
        PageResult<ErpExpenseDO> pageResult = expenseMapper.selectPage(pageReqVO);
        List<ErpExpenseDO> list = pageResult.getList();
        if (!list.isEmpty()) {
            Set<Long> orderIds = list.stream().map(ErpExpenseDO::getOrderId)
                    .filter(Objects::nonNull).collect(Collectors.toSet());
            if (!orderIds.isEmpty()) {
                List<ErpOrderDO> orders = orderMapper.selectBatchIds(orderIds);
                Map<Long, Integer> statusMap = orders.stream()
                        .collect(Collectors.toMap(ErpOrderDO::getId, ErpOrderDO::getStatus));
                list.forEach(e -> e.setOrderStatus(statusMap.get(e.getOrderId())));
            }
        }
        return pageResult;
    }

    @Override
    public List<ErpExpenseDO> getExpenseList() {
        return expenseMapper.selectListByStoreId(ErpStoreContext.getStoreId());
    }

}