package com.nexloko.lkl.module.erp.dal.mysql.expense;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.erp.controller.admin.expense.vo.ErpExpensePageReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.expense.ErpExpenseDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * ERP 费用 Mapper
 *
 * @author lkl
 */
@Mapper
public interface ErpExpenseMapper extends BaseMapperX<ErpExpenseDO> {

    default PageResult<ErpExpenseDO> selectPage(ErpExpensePageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<ErpExpenseDO>()
                .eqIfPresent(ErpExpenseDO::getOrderId, reqVO.getOrderId())
                .eqIfPresent(ErpExpenseDO::getExpenseType, reqVO.getExpenseType())
                .eqIfPresent(ErpExpenseDO::getStoreId, reqVO.getStoreId())
                .betweenIfPresent(ErpExpenseDO::getExpenseDate, reqVO.getExpenseDate())
                .betweenIfPresent(ErpExpenseDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(ErpExpenseDO::getId));
    }

    default java.util.List<ErpExpenseDO> selectListByStoreId(Long storeId) {
        if (storeId == null) {
            return selectList();
        }
        return selectList(new LambdaQueryWrapperX<ErpExpenseDO>()
                .eq(ErpExpenseDO::getStoreId, storeId));
    }

}