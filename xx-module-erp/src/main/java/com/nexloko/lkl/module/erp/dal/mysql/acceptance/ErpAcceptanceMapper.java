package com.nexloko.lkl.module.erp.dal.mysql.acceptance;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.erp.controller.admin.acceptance.vo.ErpAcceptancePageReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.acceptance.ErpAcceptanceDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * ERP 验收 Mapper
 *
 * @author lkl
 */
@Mapper
public interface ErpAcceptanceMapper extends BaseMapperX<ErpAcceptanceDO> {

    default PageResult<ErpAcceptanceDO> selectPage(ErpAcceptancePageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<ErpAcceptanceDO>()
                .eqIfPresent(ErpAcceptanceDO::getOrderId, reqVO.getOrderId())
                .eqIfPresent(ErpAcceptanceDO::getStoreId, reqVO.getStoreId())
                .likeIfPresent(ErpAcceptanceDO::getOrderNo, reqVO.getOrderNo())
                .eqIfPresent(ErpAcceptanceDO::getStatus, reqVO.getStatus())
                .betweenIfPresent(ErpAcceptanceDO::getAcceptanceDate, reqVO.getAcceptanceDate())
                .betweenIfPresent(ErpAcceptanceDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(ErpAcceptanceDO::getId));
    }

    default java.util.List<ErpAcceptanceDO> selectListByStoreId(Long storeId) {
        if (storeId == null) {
            return selectList();
        }
        return selectList(new LambdaQueryWrapperX<ErpAcceptanceDO>()
                .eq(ErpAcceptanceDO::getStoreId, storeId));
    }

}