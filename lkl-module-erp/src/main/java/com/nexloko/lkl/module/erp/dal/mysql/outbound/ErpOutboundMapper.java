package com.nexloko.lkl.module.erp.dal.mysql.outbound;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.erp.controller.admin.outbound.vo.ErpOutboundPageReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.outbound.ErpOutboundDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * ERP 出库单 Mapper
 *
 * @author lkl
 */
@Mapper
public interface ErpOutboundMapper extends BaseMapperX<ErpOutboundDO> {

    default PageResult<ErpOutboundDO> selectPage(ErpOutboundPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<ErpOutboundDO>()
                .likeIfPresent(ErpOutboundDO::getOutboundNo, reqVO.getOutboundNo())
                .likeIfPresent(ErpOutboundDO::getOrderNo, reqVO.getOrderNo())
                .likeIfPresent(ErpOutboundDO::getFactoryName, reqVO.getFactoryName())
                .eqIfPresent(ErpOutboundDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(ErpOutboundDO::getStatus, reqVO.getStatus())
                .betweenIfPresent(ErpOutboundDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(ErpOutboundDO::getId));
    }

    /**
     * 按门店查询出库单
     *
     * @param storeId 门店编号，对应 h_store.id
     */
    default List<ErpOutboundDO> selectListByStoreId(Long storeId) {
        return selectList(new LambdaQueryWrapperX<ErpOutboundDO>()
                .eq(ErpOutboundDO::getStoreId, storeId)
                .orderByDesc(ErpOutboundDO::getId));
    }

}