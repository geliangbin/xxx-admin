package com.nexloko.lkl.module.erp.service.finance.account;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.finance.account.vo.ErpFinanceAccountPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.finance.account.vo.ErpFinanceAccountSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.finance.account.ErpFinanceAccountDO;

import javax.validation.Valid;
import java.util.List;

/**
 * ERP 账户 Service 接口
 *
 * @author lkl
 */
public interface ErpFinanceAccountService {

    /**
     * 创建账户
     */
    Long createFinanceAccount(@Valid ErpFinanceAccountSaveReqVO createReqVO);

    /**
     * 更新账户
     */
    void updateFinanceAccount(@Valid ErpFinanceAccountSaveReqVO updateReqVO);

    /**
     * 删除账户
     */
    void deleteFinanceAccount(Long id);

    /**
     * 获得账户
     */
    ErpFinanceAccountDO getFinanceAccount(Long id);

    /**
     * 获得账户分页
     */
    PageResult<ErpFinanceAccountDO> getFinanceAccountPage(ErpFinanceAccountPageReqVO pageReqVO);

    /**
     * 获得账户列表
     */
    List<ErpFinanceAccountDO> getFinanceAccountList();

    /**
     * 修改账户默认状态
     */
    void updateFinanceAccountDefaultStatus(Long id, Boolean defaultStatus);

}
