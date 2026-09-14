package com.nexloko.lkl.module.erp.service.expense;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.expense.vo.ErpExpensePageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.expense.vo.ErpExpenseSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.expense.ErpExpenseDO;

import javax.validation.Valid;
import java.util.List;

/**
 * ERP 费用记录 Service 接口
 *
 * @author lkl
 */
public interface ErpExpenseService {

    /**
     * 创建费用记录
     */
    Long createExpense(@Valid ErpExpenseSaveReqVO createReqVO);

    /**
     * 更新费用记录
     */
    void updateExpense(@Valid ErpExpenseSaveReqVO updateReqVO);

    /**
     * 删除费用记录
     */
    void deleteExpense(Long id);

    /**
     * 获得费用记录
     */
    ErpExpenseDO getExpense(Long id);

    /**
     * 获得费用记录分页
     */
    PageResult<ErpExpenseDO> getExpensePage(ErpExpensePageReqVO pageReqVO);

    /**
     * 获得费用记录列表
     */
    List<ErpExpenseDO> getExpenseList();

}