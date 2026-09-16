package com.nexloko.lkl.module.erp.dal.mysql.order;

import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.erp.dal.dataobject.order.ErpOrderItemDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * ERP 订单明细 Mapper
 *
 * @author lkl
 */
@Mapper
public interface ErpOrderItemMapper extends BaseMapperX<ErpOrderItemDO> {

    default List<ErpOrderItemDO> selectListByOrderId(Long orderId) {
        return selectList(ErpOrderItemDO::getOrderId, orderId);
    }

    default int deleteByOrderId(Long orderId) {
        return delete(ErpOrderItemDO::getOrderId, orderId);
    }

}