package com.nexloko.lkl.module.erp.dal.mysql.factory;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.erp.controller.admin.factory.vo.ErpFactoryPageReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.factory.ErpFactoryDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * ERP 工厂 Mapper
 *
 * @author lkl
 */
@Mapper
public interface ErpFactoryMapper extends BaseMapperX<ErpFactoryDO> {

    default PageResult<ErpFactoryDO> selectPage(ErpFactoryPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<ErpFactoryDO>()
                .likeIfPresent(ErpFactoryDO::getName, reqVO.getName())
                .likeIfPresent(ErpFactoryDO::getContact, reqVO.getContact())
                .likeIfPresent(ErpFactoryDO::getPhone, reqVO.getPhone())
                .eqIfPresent(ErpFactoryDO::getStatus, reqVO.getStatus())
                .eqIfPresent(ErpFactoryDO::getStoreId, reqVO.getStoreId())
                .betweenIfPresent(ErpFactoryDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(ErpFactoryDO::getId));
    }

    default java.util.List<ErpFactoryDO> selectListByStoreId(Long storeId) {
        if (storeId == null) {
            return selectList();
        }
        return selectList(new LambdaQueryWrapperX<ErpFactoryDO>()
                .eq(ErpFactoryDO::getStoreId, storeId));
    }

}