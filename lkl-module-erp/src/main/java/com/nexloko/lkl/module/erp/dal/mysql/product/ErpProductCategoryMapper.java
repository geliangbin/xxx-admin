package com.nexloko.lkl.module.erp.dal.mysql.product;

import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.erp.dal.dataobject.product.ErpProductCategoryDO;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * ERP 产品分类 Mapper
 *
 * @author lkl
 */
@Mapper
public interface ErpProductCategoryMapper extends BaseMapperX<ErpProductCategoryDO> {

    default List<ErpProductCategoryDO> selectListByStatus(Integer status) {
        return selectList(ErpProductCategoryDO::getStatus, status);
    }

    default java.util.List<ErpProductCategoryDO> selectListByStoreId(Long storeId) {
        if (storeId == null) {
            return selectList();
        }
        return selectList(new LambdaQueryWrapperX<ErpProductCategoryDO>()
                .eq(ErpProductCategoryDO::getStoreId, storeId));
    }

}