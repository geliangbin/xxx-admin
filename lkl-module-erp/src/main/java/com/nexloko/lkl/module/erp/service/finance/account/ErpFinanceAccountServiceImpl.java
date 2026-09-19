package com.nexloko.lkl.module.erp.service.finance.account;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.finance.account.vo.ErpFinanceAccountPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.finance.account.vo.ErpFinanceAccountSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.finance.account.ErpFinanceAccountDO;
import com.nexloko.lkl.module.erp.dal.mysql.finance.account.ErpFinanceAccountMapper;
import com.nexloko.lkl.module.erp.util.ErpStoreContext;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.erp.enums.ErrorCodeConstants.FINANCE_ACCOUNT_NOT_EXISTS;

/**
 * ERP 账户 Service 实现类
 *
 * @author lkl
 */
@Service
@Validated
public class ErpFinanceAccountServiceImpl implements ErpFinanceAccountService {

    @Resource
    private ErpFinanceAccountMapper financeAccountMapper;

    @Override
    public Long createFinanceAccount(ErpFinanceAccountSaveReqVO createReqVO) {
        ErpFinanceAccountDO account = ErpFinanceAccountDO.builder()
                .name(createReqVO.getName())
                .no(createReqVO.getNo())
                .remark(createReqVO.getRemark())
                .status(createReqVO.getStatus())
                .sort(createReqVO.getSort())
                .defaultStatus(createReqVO.getDefaultStatus())
                .storeId(ErpStoreContext.getStoreId())
                .build();
        financeAccountMapper.insert(account);
        return account.getId();
    }

    @Override
    public void updateFinanceAccount(ErpFinanceAccountSaveReqVO updateReqVO) {
        validateFinanceAccountExists(updateReqVO.getId());
        ErpFinanceAccountDO updateObj = ErpFinanceAccountDO.builder()
                .id(updateReqVO.getId())
                .name(updateReqVO.getName())
                .no(updateReqVO.getNo())
                .remark(updateReqVO.getRemark())
                .status(updateReqVO.getStatus())
                .sort(updateReqVO.getSort())
                .defaultStatus(updateReqVO.getDefaultStatus())
                .build();
        financeAccountMapper.updateById(updateObj);
    }

    @Override
    public void deleteFinanceAccount(Long id) {
        validateFinanceAccountExists(id);
        financeAccountMapper.deleteById(id);
    }

    private void validateFinanceAccountExists(Long id) {
        if (financeAccountMapper.selectById(id) == null) {
            throw exception(FINANCE_ACCOUNT_NOT_EXISTS);
        }
    }

    @Override
    public ErpFinanceAccountDO getFinanceAccount(Long id) {
        return financeAccountMapper.selectById(id);
    }

    @Override
    public PageResult<ErpFinanceAccountDO> getFinanceAccountPage(ErpFinanceAccountPageReqVO pageReqVO) {
        if (pageReqVO.getStoreId() == null) {
            pageReqVO.setStoreId(ErpStoreContext.getStoreId());
        }
        return financeAccountMapper.selectPage(pageReqVO);
    }

    @Override
    public List<ErpFinanceAccountDO> getFinanceAccountList() {
        return financeAccountMapper.selectListByStoreId(ErpStoreContext.getStoreId());
    }

    @Override
    public void updateFinanceAccountDefaultStatus(Long id, Boolean defaultStatus) {
        validateFinanceAccountExists(id);
        ErpFinanceAccountDO updateObj = ErpFinanceAccountDO.builder()
                .id(id)
                .defaultStatus(defaultStatus)
                .build();
        financeAccountMapper.updateById(updateObj);
    }

}
