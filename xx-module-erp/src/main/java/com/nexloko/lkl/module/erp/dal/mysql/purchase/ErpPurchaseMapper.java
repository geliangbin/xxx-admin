package com.nexloko.lkl.module.erp.dal.mysql.purchase;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.erp.controller.admin.purchase.vo.ErpPurchasePageReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.purchase.ErpPurchaseDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * ERP 采购单 Mapper
 *
 * @author lkl
 */
@Mapper
public interface ErpPurchaseMapper extends BaseMapperX<ErpPurchaseDO> {

    default PageResult<ErpPurchaseDO> selectPage(ErpPurchasePageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<ErpPurchaseDO>()
                .likeIfPresent(ErpPurchaseDO::getPurchaseNo, reqVO.getPurchaseNo())
                .likeIfPresent(ErpPurchaseDO::getOrderNo, reqVO.getOrderNo())
                .likeIfPresent(ErpPurchaseDO::getFactoryName, reqVO.getFactoryName())
                .eqIfPresent(ErpPurchaseDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(ErpPurchaseDO::getStatus, reqVO.getStatus())
                .eqIfPresent(ErpPurchaseDO::getPaymentStatus, reqVO.getPaymentStatus())
                .betweenIfPresent(ErpPurchaseDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(ErpPurchaseDO::getId));
    }

    default java.util.List<ErpPurchaseDO> selectListByStoreId(Long storeId) {
        if (storeId == null) {
            return selectList();
        }
        return selectList(new LambdaQueryWrapperX<ErpPurchaseDO>()
                .eq(ErpPurchaseDO::getStoreId, storeId));
    }

}