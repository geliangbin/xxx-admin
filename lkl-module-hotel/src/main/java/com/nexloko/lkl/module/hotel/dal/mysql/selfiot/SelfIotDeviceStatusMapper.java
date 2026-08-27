package com.nexloko.lkl.module.hotel.dal.mysql.selfiot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceStatusDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;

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

    default SelfIotDeviceStatusDO selectByDeviceMac(String deviceMac) {
        String mac = normalizeMac(deviceMac);
        if (mac == null) return null;
        return selectOne(new LambdaQueryWrapper<SelfIotDeviceStatusDO>()
                .eq(SelfIotDeviceStatusDO::getDeviceMac, mac)
                .eq(SelfIotDeviceStatusDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    default int updateLastSeenByDeviceId(Long deviceId, String lastEventJson, LocalDateTime reportTime) {
        if (deviceId == null) return 0;
        LocalDateTime effectiveReportTime = reportTime == null ? LocalDateTime.now() : reportTime;
        LambdaUpdateWrapper<SelfIotDeviceStatusDO> wrapper = new LambdaUpdateWrapper<SelfIotDeviceStatusDO>()
                .set(SelfIotDeviceStatusDO::getOnlineStatus, 1)
                .set(lastEventJson != null, SelfIotDeviceStatusDO::getLastEventJson, lastEventJson)
                .set(SelfIotDeviceStatusDO::getLastReportTime, effectiveReportTime)
                .set(SelfIotDeviceStatusDO::getLastSeenTime, LocalDateTime.now())
                .eq(SelfIotDeviceStatusDO::getDeviceId, deviceId)
                .eq(SelfIotDeviceStatusDO::getDeleted, false)
                .and(w -> w.isNull(SelfIotDeviceStatusDO::getLastReportTime)
                        .or().le(SelfIotDeviceStatusDO::getLastReportTime, effectiveReportTime));
        return update(null, wrapper);
    }

    static String normalizeMac(String mac) {
        if (mac == null) return null;
        String value = mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
        return value.isEmpty() ? null : value;
    }
}
