package com.nexloko.lkl.module.erp.dal.mysql.delivery;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.erp.controller.admin.delivery.vo.ErpDeliveryPageReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.delivery.ErpDeliveryDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * ERP 工厂发货 Mapper
 *
 * @author lkl
 */
@Mapper
public interface ErpDeliveryMapper extends BaseMapperX<ErpDeliveryDO> {

    default PageResult<ErpDeliveryDO> selectPage(ErpDeliveryPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<ErpDeliveryDO>()
                .likeIfPresent(ErpDeliveryDO::getOutboundNo, reqVO.getOutboundNo())
                .likeIfPresent(ErpDeliveryDO::getOrderNo, reqVO.getOrderNo())
                .likeIfPresent(ErpDeliveryDO::getLogisticsNo, reqVO.getLogisticsNo())
                .eqIfPresent(ErpDeliveryDO::getStatus, reqVO.getStatus())
                .betweenIfPresent(ErpDeliveryDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(ErpDeliveryDO::getId));
    }

}