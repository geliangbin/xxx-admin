package com.nexloko.lkl.module.hotel.dal.mysql.iot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceSessionDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * MQTT 设备在线会话 Mapper。
 */
@Mapper
public interface IotDeviceSessionMapper extends BaseMapperX<IotDeviceSessionDO> {

    default IotDeviceSessionDO selectByClientId(String clientId) {
        if (clientId == null || clientId.trim().isEmpty()) {
            return null;
        }
        return selectOne(new LambdaQueryWrapper<IotDeviceSessionDO>()
                .eq(IotDeviceSessionDO::getClientId, clientId)
                .eq(IotDeviceSessionDO::getDeleted, false)
                .last("LIMIT 1"));
    }

}
