package com.nexloko.lkl.module.erp.dal.mysql.finance.payment;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.erp.controller.admin.finance.payment.vo.ErpFinancePaymentPageReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.finance.payment.ErpFinancePaymentDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * ERP 付款单 Mapper
 *
 * @author lkl
 */
@Mapper
public interface ErpFinancePaymentMapper extends BaseMapperX<ErpFinancePaymentDO> {

    default PageResult<ErpFinancePaymentDO> selectPage(ErpFinancePaymentPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<ErpFinancePaymentDO>()
                .likeIfPresent(ErpFinancePaymentDO::getNo, reqVO.getNo())
                .eqIfPresent(ErpFinancePaymentDO::getSupplierId, reqVO.getSupplierId())
                .eqIfPresent(ErpFinancePaymentDO::getPurchaseId, reqVO.getPurchaseId())
                .eqIfPresent(ErpFinancePaymentDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(ErpFinancePaymentDO::getAccountId, reqVO.getAccountId())
                .eqIfPresent(ErpFinancePaymentDO::getStatus, reqVO.getStatus())
                .betweenIfPresent(ErpFinancePaymentDO::getPaymentDate, reqVO.getPaymentDate())
                .betweenIfPresent(ErpFinancePaymentDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(ErpFinancePaymentDO::getId));
    }

    default java.util.List<ErpFinancePaymentDO> selectListByStoreId(Long storeId) {
        if (storeId == null) {
            return selectList();
        }
        return selectList(new LambdaQueryWrapperX<ErpFinancePaymentDO>()
                .eq(ErpFinancePaymentDO::getStoreId, storeId));
    }

}
