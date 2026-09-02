package com.nexloko.lkl.module.hotel.dal.mysql.iot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceShadowDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface IotDeviceShadowMapper extends BaseMapperX<IotDeviceShadowDO> {
    default IotDeviceShadowDO selectByDeviceId(Long deviceId) {
        if (deviceId == null) return null;
        return selectOne(new LambdaQueryWrapper<IotDeviceShadowDO>().eq(IotDeviceShadowDO::getDeviceId, deviceId).last("LIMIT 1"));
    }
}
