package com.nexloko.lkl.module.hotel.dal.mysql.iot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceAuthDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * MQTT 设备三元组认证 Mapper。
 */
@Mapper
public interface IotDeviceAuthMapper extends BaseMapperX<IotDeviceAuthDO> {

    default IotDeviceAuthDO selectByDeviceDbId(Long deviceDbId) {
        if (deviceDbId == null) {
            return null;
        }
        return selectOne(new LambdaQueryWrapper<IotDeviceAuthDO>()
                .eq(IotDeviceAuthDO::getDeviceDbId, deviceDbId)
                .eq(IotDeviceAuthDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    default IotDeviceAuthDO selectByProductKeyAndDeviceMac(String productKey, String deviceMac) {
        if (productKey == null || productKey.trim().isEmpty()
                || deviceMac == null || deviceMac.trim().isEmpty()) {
            return null;
        }
        return selectOne(new LambdaQueryWrapper<IotDeviceAuthDO>()
                .eq(IotDeviceAuthDO::getProductKey, productKey)
                .eq(IotDeviceAuthDO::getDeviceMac, deviceMac)
                .eq(IotDeviceAuthDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    default IotDeviceAuthDO selectByClientId(String clientId) {
        if (clientId == null || clientId.trim().isEmpty()) {
            return null;
        }
        return selectOne(new LambdaQueryWrapper<IotDeviceAuthDO>()
                .eq(IotDeviceAuthDO::getClientId, clientId)
                .eq(IotDeviceAuthDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    /**
     * 三元组成功完成 MQTT 连接后，把下发状态推进为“已激活”。
     * 已激活记录重复连接只做幂等更新，不会降级。
     */
    default int markProvisionActivated(Long authId, java.time.LocalDateTime authTime, String updater) {
        if (authId == null) {
            return 0;
        }
        return update(null, new LambdaUpdateWrapper<IotDeviceAuthDO>()
                .set(IotDeviceAuthDO::getProvisionStatus, 2)
                .set(authTime != null, IotDeviceAuthDO::getLastAuthTime, authTime)
                .set(IotDeviceAuthDO::getUpdater, updater)
                .eq(IotDeviceAuthDO::getId, authId)
                .eq(IotDeviceAuthDO::getDeleted, false));
    }

}
