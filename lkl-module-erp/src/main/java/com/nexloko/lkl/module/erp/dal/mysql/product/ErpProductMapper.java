package com.nexloko.lkl.module.erp.dal.mysql.product;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.erp.controller.admin.product.vo.ErpProductPageReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.product.ErpProductDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * ERP 产品 Mapper
 *
 * @author lkl
 */
@Mapper
public interface ErpProductMapper extends BaseMapperX<ErpProductDO> {

    default PageResult<ErpProductDO> selectPage(ErpProductPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<ErpProductDO>()
                .likeIfPresent(ErpProductDO::getName, reqVO.getName())
                .eqIfPresent(ErpProductDO::getCategoryId, reqVO.getCategoryId())
                .eqIfPresent(ErpProductDO::getStatus, reqVO.getStatus())
                .eqIfPresent(ErpProductDO::getStoreId, reqVO.getStoreId())
                .betweenIfPresent(ErpProductDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(ErpProductDO::getId));
    }

    default List<ErpProductDO> selectListByStatus(Integer status) {
        return selectList(new LambdaQueryWrapperX<ErpProductDO>()
                .eqIfPresent(ErpProductDO::getStatus, status));
    }

    default java.util.List<ErpProductDO> selectListByStoreId(Long storeId) {
        if (storeId == null) {
            return selectList();
        }
        return selectList(new LambdaQueryWrapperX<ErpProductDO>()
                .eq(ErpProductDO::getStoreId, storeId));
    }

}