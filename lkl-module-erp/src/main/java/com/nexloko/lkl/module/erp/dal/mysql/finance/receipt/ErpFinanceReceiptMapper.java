package com.nexloko.lkl.module.erp.dal.mysql.finance.receipt;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.erp.controller.admin.finance.receipt.vo.ErpFinanceReceiptPageReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.finance.receipt.ErpFinanceReceiptDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * ERP 收款单 Mapper
 *
 * @author lkl
 */
@Mapper
public interface ErpFinanceReceiptMapper extends BaseMapperX<ErpFinanceReceiptDO> {

    default PageResult<ErpFinanceReceiptDO> selectPage(ErpFinanceReceiptPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<ErpFinanceReceiptDO>()
                .likeIfPresent(ErpFinanceReceiptDO::getNo, reqVO.getNo())
                .eqIfPresent(ErpFinanceReceiptDO::getOrderId, reqVO.getOrderId())
                .eqIfPresent(ErpFinanceReceiptDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(ErpFinanceReceiptDO::getAccountId, reqVO.getAccountId())
                .eqIfPresent(ErpFinanceReceiptDO::getStatus, reqVO.getStatus())
                .betweenIfPresent(ErpFinanceReceiptDO::getReceiptDate, reqVO.getReceiptDate())
                .betweenIfPresent(ErpFinanceReceiptDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(ErpFinanceReceiptDO::getId));
    }

    default java.util.List<ErpFinanceReceiptDO> selectListByStoreId(Long storeId) {
        if (storeId == null) {
            return selectList();
        }
        return selectList(new LambdaQueryWrapperX<ErpFinanceReceiptDO>()
                .eq(ErpFinanceReceiptDO::getStoreId, storeId));
    }

}
