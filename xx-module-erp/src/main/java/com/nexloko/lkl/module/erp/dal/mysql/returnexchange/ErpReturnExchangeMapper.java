package com.nexloko.lkl.module.erp.dal.mysql.returnexchange;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.erp.controller.admin.returnexchange.vo.ErpReturnExchangePageReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.returnexchange.ErpReturnExchangeDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * ERP 退换货 Mapper
 *
 * @author lkl
 */
@Mapper
public interface ErpReturnExchangeMapper extends BaseMapperX<ErpReturnExchangeDO> {

    default PageResult<ErpReturnExchangeDO> selectPage(ErpReturnExchangePageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<ErpReturnExchangeDO>()
                .eqIfPresent(ErpReturnExchangeDO::getOrderId, reqVO.getOrderId())
                .eqIfPresent(ErpReturnExchangeDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(ErpReturnExchangeDO::getProductId, reqVO.getProductId())
                .eqIfPresent(ErpReturnExchangeDO::getType, reqVO.getType())
                .eqIfPresent(ErpReturnExchangeDO::getStatus, reqVO.getStatus())
                .betweenIfPresent(ErpReturnExchangeDO::getApplyDate, reqVO.getApplyDate())
                .betweenIfPresent(ErpReturnExchangeDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(ErpReturnExchangeDO::getId));
    }

    default java.util.List<ErpReturnExchangeDO> selectListByStoreId(Long storeId) {
        if (storeId == null) {
            return selectList();
        }
        return selectList(new LambdaQueryWrapperX<ErpReturnExchangeDO>()
                .eq(ErpReturnExchangeDO::getStoreId, storeId));
    }

}