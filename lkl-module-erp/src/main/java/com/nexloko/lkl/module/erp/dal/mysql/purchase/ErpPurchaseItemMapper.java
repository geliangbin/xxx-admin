package com.nexloko.lkl.module.erp.dal.mysql.purchase;

import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.erp.dal.dataobject.purchase.ErpPurchaseItemDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * ERP 采购明细 Mapper
 *
 * @author lkl
 */
@Mapper
public interface ErpPurchaseItemMapper extends BaseMapperX<ErpPurchaseItemDO> {

    default List<ErpPurchaseItemDO> selectListByPurchaseId(Long purchaseId) {
        return selectList(ErpPurchaseItemDO::getPurchaseId, purchaseId);
    }

    default int deleteByPurchaseId(Long purchaseId) {
        return delete(ErpPurchaseItemDO::getPurchaseId, purchaseId);
    }

}