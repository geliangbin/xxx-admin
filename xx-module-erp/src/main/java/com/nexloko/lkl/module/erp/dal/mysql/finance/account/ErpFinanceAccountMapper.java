package com.nexloko.lkl.module.erp.dal.mysql.finance.account;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.erp.controller.admin.finance.account.vo.ErpFinanceAccountPageReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.finance.account.ErpFinanceAccountDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * ERP 账户 Mapper
 *
 * @author lkl
 */
@Mapper
public interface ErpFinanceAccountMapper extends BaseMapperX<ErpFinanceAccountDO> {

    default PageResult<ErpFinanceAccountDO> selectPage(ErpFinanceAccountPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<ErpFinanceAccountDO>()
                .likeIfPresent(ErpFinanceAccountDO::getName, reqVO.getName())
                .likeIfPresent(ErpFinanceAccountDO::getNo, reqVO.getNo())
                .eqIfPresent(ErpFinanceAccountDO::getStatus, reqVO.getStatus())
                .eqIfPresent(ErpFinanceAccountDO::getStoreId, reqVO.getStoreId())
                .betweenIfPresent(ErpFinanceAccountDO::getCreateTime, reqVO.getCreateTime())
                .orderByAsc(ErpFinanceAccountDO::getSort));
    }

    default java.util.List<ErpFinanceAccountDO> selectListByStoreId(Long storeId) {
        if (storeId == null) {
            return selectList();
        }
        return selectList(new LambdaQueryWrapperX<ErpFinanceAccountDO>()
                .eq(ErpFinanceAccountDO::getStoreId, storeId));
    }

}
