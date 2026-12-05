package com.nexloko.lkl.module.hotel.dal.mysql.iot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotThingModelDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.Collections;
import java.util.List;

@Mapper
public interface IotThingModelMapper extends BaseMapperX<IotThingModelDO> {
    default List<IotThingModelDO> selectListByProductId(Long productId) {
        if (productId == null) return Collections.emptyList();
        return selectList(new LambdaQueryWrapper<IotThingModelDO>()
                .eq(IotThingModelDO::getProductId, productId).eq(IotThingModelDO::getDeleted, false)
                .orderByAsc(IotThingModelDO::getType).orderByAsc(IotThingModelDO::getId));
    }
}
