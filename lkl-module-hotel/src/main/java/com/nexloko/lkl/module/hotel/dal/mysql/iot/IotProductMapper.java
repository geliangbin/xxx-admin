package com.nexloko.lkl.module.hotel.dal.mysql.iot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotProductDO;
import org.apache.ibatis.annotations.Mapper;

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

}
