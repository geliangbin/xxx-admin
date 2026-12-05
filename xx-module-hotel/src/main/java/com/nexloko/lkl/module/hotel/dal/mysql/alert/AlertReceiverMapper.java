package com.nexloko.lkl.module.hotel.dal.mysql.alert;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertReceiverPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertReceiverDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface AlertReceiverMapper extends BaseMapperX<AlertReceiverDO> {

    default PageResult<AlertReceiverDO> selectPage(AlertReceiverPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<AlertReceiverDO>()
                .eqIfPresent(AlertReceiverDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(AlertReceiverDO::getUserId, reqVO.getUserId())
                .likeIfPresent(AlertReceiverDO::getReceiverName, reqVO.getReceiverName())
                .eqIfPresent(AlertReceiverDO::getPhone, reqVO.getPhone())
                .eqIfPresent(AlertReceiverDO::getEnableStatus, reqVO.getEnableStatus())
                .betweenIfPresent(AlertReceiverDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(AlertReceiverDO::getId));
    }

    default PageResult<AlertReceiverDO> selectPageScoped(AlertReceiverPageReqVO reqVO, List<Long> stores) {
        if (stores == null || stores.isEmpty()) return PageResult.empty();
        return selectPage(reqVO, new LambdaQueryWrapperX<AlertReceiverDO>()
                .in(AlertReceiverDO::getStoreId, stores)
                .eqIfPresent(AlertReceiverDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(AlertReceiverDO::getUserId, reqVO.getUserId())
                .likeIfPresent(AlertReceiverDO::getReceiverName, reqVO.getReceiverName())
                .eqIfPresent(AlertReceiverDO::getPhone, reqVO.getPhone())
                .eqIfPresent(AlertReceiverDO::getEnableStatus, reqVO.getEnableStatus())
                .betweenIfPresent(AlertReceiverDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(AlertReceiverDO::getId));
    }

    default List<AlertReceiverDO> selectEnabledByStoreId(Long storeId) {
        return selectList(new LambdaQueryWrapper<AlertReceiverDO>()
                .eq(storeId != null, AlertReceiverDO::getStoreId, storeId)
                .eq(AlertReceiverDO::getEnableStatus, 1)
                .eq(AlertReceiverDO::getDeleted, false)
                .orderByAsc(AlertReceiverDO::getId));
    }
}
