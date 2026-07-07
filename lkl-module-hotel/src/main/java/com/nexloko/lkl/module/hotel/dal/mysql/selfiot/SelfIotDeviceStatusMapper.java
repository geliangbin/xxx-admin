package com.nexloko.lkl.module.hotel.dal.mysql.selfiot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceStatusDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SelfIotDeviceStatusMapper extends BaseMapperX<SelfIotDeviceStatusDO> {
    default SelfIotDeviceStatusDO selectByDeviceId(Long deviceId) {
        if (deviceId == null) return null;
        return selectOne(new LambdaQueryWrapper<SelfIotDeviceStatusDO>()
                .eq(SelfIotDeviceStatusDO::getDeviceId, deviceId)
                .eq(SelfIotDeviceStatusDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    default SelfIotDeviceStatusDO selectByBindId(Long bindId) {
        if (bindId == null) return null;
        return selectOne(new LambdaQueryWrapper<SelfIotDeviceStatusDO>()
                .eq(SelfIotDeviceStatusDO::getBindId, bindId)
                .eq(SelfIotDeviceStatusDO::getDeleted, false)
                .last("LIMIT 1"));
    }
}
