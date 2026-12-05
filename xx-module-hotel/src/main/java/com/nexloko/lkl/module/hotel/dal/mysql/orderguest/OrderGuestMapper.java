package com.nexloko.lkl.module.hotel.dal.mysql.orderguest;

import java.util.*;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.orderguest.OrderGuestDO;
import org.apache.ibatis.annotations.Mapper;
import com.nexloko.lkl.module.hotel.controller.admin.orderguest.vo.*;

/**
 * 入住单-客人关联 Mapper
 *
 * @author 耐克斯
 */
@Mapper
public interface OrderGuestMapper extends BaseMapperX<OrderGuestDO> {

    default PageResult<OrderGuestDO> selectPage(OrderGuestPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<OrderGuestDO>()
                .eqIfPresent(OrderGuestDO::getOrderId, reqVO.getOrderId())
                .eqIfPresent(OrderGuestDO::getGuestId, reqVO.getGuestId())
                .eqIfPresent(OrderGuestDO::getLiveInAt, reqVO.getLiveInAt())
                .eqIfPresent(OrderGuestDO::getLiveOutAt, reqVO.getLiveOutAt())
                .eqIfPresent(OrderGuestDO::getStatus, reqVO.getStatus())
                .eqIfPresent(OrderGuestDO::getIsMain, reqVO.getIsMain())
                .orderByDesc(OrderGuestDO::getId));
    }

}