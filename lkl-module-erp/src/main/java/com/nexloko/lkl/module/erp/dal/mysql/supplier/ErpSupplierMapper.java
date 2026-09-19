package com.nexloko.lkl.module.erp.dal.mysql.supplier;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.erp.controller.admin.supplier.vo.ErpSupplierPageReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.supplier.ErpSupplierDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * ERP 供应商 Mapper
 *
 * @author lkl
 */
@Mapper
public interface ErpSupplierMapper extends BaseMapperX<ErpSupplierDO> {

    default PageResult<ErpSupplierDO> selectPage(ErpSupplierPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<ErpSupplierDO>()
                .likeIfPresent(ErpSupplierDO::getName, reqVO.getName())
                .likeIfPresent(ErpSupplierDO::getContact, reqVO.getContact())
                .likeIfPresent(ErpSupplierDO::getPhone, reqVO.getPhone())
                .eqIfPresent(ErpSupplierDO::getStatus, reqVO.getStatus())
                .eqIfPresent(ErpSupplierDO::getStoreId, reqVO.getStoreId())
                .betweenIfPresent(ErpSupplierDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(ErpSupplierDO::getId));
    }

    default java.util.List<ErpSupplierDO> selectListByStoreId(Long storeId) {
        if (storeId == null) {
            return selectList();
        }
        return selectList(new LambdaQueryWrapperX<ErpSupplierDO>()
                .eq(ErpSupplierDO::getStoreId, storeId));
    }

}