package com.nexloko.lkl.module.hotel.dal.mysql.iot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotProductDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.Collections;
import java.util.List;

/**
 * MQTT 产品身份 Mapper。
 */
@Mapper
public interface IotProductMapper extends BaseMapperX<IotProductDO> {

    default IotProductDO selectByModelId(Long modelId) {
        if (modelId == null) {
            return null;
        }
        return selectOne(new LambdaQueryWrapper<IotProductDO>()
                .eq(IotProductDO::getModelId, modelId)
                .eq(IotProductDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    default IotProductDO selectByProductKey(String productKey) {
        if (productKey == null || productKey.trim().isEmpty()) return null;
        return selectOne(new LambdaQueryWrapper<IotProductDO>()
                .eq(IotProductDO::getProductKey, productKey.trim())
                .eq(IotProductDO::getDeleted, false).last("LIMIT 1"));
    }

    default List<IotProductDO> selectEnabledList(Integer connectType) {
        return selectList(new LambdaQueryWrapper<IotProductDO>()
                .eq(IotProductDO::getDeleted, false)
                .eq(IotProductDO::getStatus, 1)
                .eq(connectType != null, IotProductDO::getConnectType, connectType)
                .orderByDesc(IotProductDO::getId));
    }

}
