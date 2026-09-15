package com.nexloko.lkl.module.erp.service.finance.receipt;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.finance.receipt.vo.ErpFinanceReceiptPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.finance.receipt.vo.ErpFinanceReceiptRespVO;
import com.nexloko.lkl.module.erp.controller.admin.finance.receipt.vo.ErpFinanceReceiptSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.finance.receipt.ErpFinanceReceiptDO;

import javax.validation.Valid;
import java.util.List;

/**
 * ERP 收款单 Service 接口
 *
 * @author lkl
 */
public interface ErpFinanceReceiptService {

    /**
     * 创建收款单
     */
    Long createFinanceReceipt(@Valid ErpFinanceReceiptSaveReqVO createReqVO);

    /**
     * 更新收款单
     */
    void updateFinanceReceipt(@Valid ErpFinanceReceiptSaveReqVO updateReqVO);

    /**
     * 删除收款单
     */
    void deleteFinanceReceipt(Long id);

    /**
     * 审核收款单
     */
    void auditFinanceReceipt(Long id);

    /**
     * 获得收款单（含客户名称、账户名称）
     */
    ErpFinanceReceiptRespVO getFinanceReceiptDetail(Long id);

    /**
     * 获得收款单分页（含客户名称、账户名称）
     */
    PageResult<ErpFinanceReceiptRespVO> getFinanceReceiptDetailPage(ErpFinanceReceiptPageReqVO pageReqVO);

    /**
     * 获得收款单列表
     */
    List<ErpFinanceReceiptDO> getFinanceReceiptList();

}
