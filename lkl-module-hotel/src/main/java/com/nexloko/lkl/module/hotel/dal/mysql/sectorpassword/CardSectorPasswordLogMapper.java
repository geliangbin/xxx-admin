package com.nexloko.lkl.module.hotel.dal.mysql.sectorpassword;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.sectorpassword.CardSectorPasswordLogDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CardSectorPasswordLogMapper extends BaseMapperX<CardSectorPasswordLogDO> {
    default CardSectorPasswordLogDO selectOperationForUpdate(Long storeId, String operationId) {
        return selectOne(new LambdaQueryWrapper<CardSectorPasswordLogDO>()
                .eq(CardSectorPasswordLogDO::getStoreId, storeId)
                .eq(CardSectorPasswordLogDO::getOperationId, operationId).last("FOR UPDATE"));
    }
}
