package com.nexloko.lkl.module.hotel.dal.mysql.iot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDevicePropertyHistoryDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.Collections;
import java.util.List;

@Mapper
public interface IotDevicePropertyHistoryMapper extends BaseMapperX<IotDevicePropertyHistoryDO> {
    default List<IotDevicePropertyHistoryDO> selectRecent(Long deviceId, String identifier, Integer limit) {
        if (deviceId == null) return Collections.emptyList();
        int size = limit == null ? 100 : Math.max(1, Math.min(limit, 1000));
        return selectList(new LambdaQueryWrapper<IotDevicePropertyHistoryDO>()
                .eq(IotDevicePropertyHistoryDO::getDeviceId, deviceId)
                .eq(identifier != null && !identifier.trim().isEmpty(), IotDevicePropertyHistoryDO::getIdentifier, identifier)
                .orderByDesc(IotDevicePropertyHistoryDO::getReportTime).last("LIMIT " + size));
    }
}
