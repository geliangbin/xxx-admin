package com.nexloko.lkl.module.hotel.dal.mysql.iot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceProfileDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface IotDeviceProfileMapper extends BaseMapperX<IotDeviceProfileDO> {
    default IotDeviceProfileDO selectByDeviceId(Long deviceId) {
        if (deviceId == null) return null;
        return selectOne(new LambdaQueryWrapper<IotDeviceProfileDO>()
                .eq(IotDeviceProfileDO::getDeviceId, deviceId).eq(IotDeviceProfileDO::getDeleted, false).last("LIMIT 1"));
    }
}
