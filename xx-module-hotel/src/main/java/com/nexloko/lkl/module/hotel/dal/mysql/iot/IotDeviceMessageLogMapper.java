package com.nexloko.lkl.module.hotel.dal.mysql.iot;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceMessageLogDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface IotDeviceMessageLogMapper extends BaseMapperX<IotDeviceMessageLogDO> {
    default PageResult<IotDeviceMessageLogDO> selectPage(PageParam page, Long deviceId, String method, Boolean upstream) {
        return selectPage(page, new LambdaQueryWrapperX<IotDeviceMessageLogDO>()
                .eqIfPresent(IotDeviceMessageLogDO::getDeviceId, deviceId)
                .likeIfPresent(IotDeviceMessageLogDO::getMethod, method)
                .eqIfPresent(IotDeviceMessageLogDO::getUpstream, upstream)
                .eq(IotDeviceMessageLogDO::getDeleted, false)
                .orderByDesc(IotDeviceMessageLogDO::getReportTime).orderByDesc(IotDeviceMessageLogDO::getId));
    }
}
