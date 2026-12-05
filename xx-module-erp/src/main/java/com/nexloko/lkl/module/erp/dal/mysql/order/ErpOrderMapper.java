package com.nexloko.lkl.module.erp.dal.mysql.order;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.erp.controller.admin.order.vo.ErpOrderPageReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.order.ErpOrderDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * ERP 客户订单 Mapper
 *
 * @author lkl
 */
@Mapper
public interface ErpOrderMapper extends BaseMapperX<ErpOrderDO> {

    default PageResult<ErpOrderDO> selectPage(ErpOrderPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<ErpOrderDO>()
                .likeIfPresent(ErpOrderDO::getOrderNo, reqVO.getOrderNo())
                .likeIfPresent(ErpOrderDO::getStoreName, reqVO.getStoreName())
                .eqIfPresent(ErpOrderDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(ErpOrderDO::getStatus, reqVO.getStatus())
                .eqIfPresent(ErpOrderDO::getPaymentStatus, reqVO.getPaymentStatus())
                .betweenIfPresent(ErpOrderDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(ErpOrderDO::getId));
    }

    default java.util.List<ErpOrderDO> selectListByStoreId(Long storeId) {
        if (storeId == null) {
            return selectList();
        }
        return selectList(new LambdaQueryWrapperX<ErpOrderDO>()
                .eq(ErpOrderDO::getStoreId, storeId));
    }

}