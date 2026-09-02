package com.nexloko.lkl.module.hotel.dal.mysql.iot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDevicePropertyLatestDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.Collections;
import java.util.List;

@Mapper
public interface IotDevicePropertyLatestMapper extends BaseMapperX<IotDevicePropertyLatestDO> {
    default IotDevicePropertyLatestDO selectByDeviceIdentifier(Long deviceId, String identifier) {
        if (deviceId == null || identifier == null) return null;
        return selectOne(new LambdaQueryWrapper<IotDevicePropertyLatestDO>()
                .eq(IotDevicePropertyLatestDO::getDeviceId, deviceId)
                .eq(IotDevicePropertyLatestDO::getIdentifier, identifier).last("LIMIT 1"));
    }
    default List<IotDevicePropertyLatestDO> selectListByDeviceId(Long deviceId) {
        if (deviceId == null) return Collections.emptyList();
        return selectList(new LambdaQueryWrapper<IotDevicePropertyLatestDO>()
                .eq(IotDevicePropertyLatestDO::getDeviceId, deviceId).orderByAsc(IotDevicePropertyLatestDO::getIdentifier));
    }
}
