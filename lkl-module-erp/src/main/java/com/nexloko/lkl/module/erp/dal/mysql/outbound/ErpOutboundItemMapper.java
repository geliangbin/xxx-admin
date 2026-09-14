package com.nexloko.lkl.module.erp.dal.mysql.outbound;

import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.erp.dal.dataobject.outbound.ErpOutboundItemDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * ERP 出库明细 Mapper
 *
 * @author lkl
 */
@Mapper
public interface ErpOutboundItemMapper extends BaseMapperX<ErpOutboundItemDO> {

    default List<ErpOutboundItemDO> selectListByOutboundId(Long outboundId) {
        return selectList(ErpOutboundItemDO::getOutboundId, outboundId);
    }

    default int deleteByOutboundId(Long outboundId) {
        return delete(ErpOutboundItemDO::getOutboundId, outboundId);
    }

}