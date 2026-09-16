package com.nexloko.lkl.module.erp.dal.mysql.customer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.erp.controller.admin.customer.vo.ErpCustomerPageReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.customer.ErpCustomerDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * ERP 客户 Mapper
 *
 * @author lkl
 */
@Mapper
public interface ErpCustomerMapper extends BaseMapperX<ErpCustomerDO> {

    default PageResult<ErpCustomerDO> selectPage(ErpCustomerPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<ErpCustomerDO>()
                .likeIfPresent(ErpCustomerDO::getName, reqVO.getName())
                .likeIfPresent(ErpCustomerDO::getContact, reqVO.getContact())
                .likeIfPresent(ErpCustomerDO::getPhone, reqVO.getPhone())
                .eqIfPresent(ErpCustomerDO::getStoreId, reqVO.getStoreId())
                .likeIfPresent(ErpCustomerDO::getStoreName, reqVO.getStoreName())
                .eqIfPresent(ErpCustomerDO::getStatus, reqVO.getStatus())
                .betweenIfPresent(ErpCustomerDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(ErpCustomerDO::getId));
    }

}