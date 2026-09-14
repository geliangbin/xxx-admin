package com.nexloko.lkl.module.erp.dal.mysql.outbound;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.erp.controller.admin.outbound.vo.ErpOutboundPageReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.outbound.ErpOutboundDO;
import org.apache.ibatis.annotations.Mapper;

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
                .eqIfPresent(ErpOutboundDO::getStatus, reqVO.getStatus())
                .betweenIfPresent(ErpOutboundDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(ErpOutboundDO::getId));
    }

}