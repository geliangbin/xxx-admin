package com.nexloko.lkl.module.hotel.dal.mysql.selfiot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceConfigDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SelfIotDeviceConfigMapper extends BaseMapperX<SelfIotDeviceConfigDO> {
    default SelfIotDeviceConfigDO selectByDeviceAndType(Long deviceId, String configType) {
        if (deviceId == null || configType == null) return null;
        return selectOne(new LambdaQueryWrapper<SelfIotDeviceConfigDO>()
                .eq(SelfIotDeviceConfigDO::getDeviceId, deviceId)
                .eq(SelfIotDeviceConfigDO::getConfigType, configType)
                .eq(SelfIotDeviceConfigDO::getDeleted, false)
                .last("LIMIT 1"));
    }
}
