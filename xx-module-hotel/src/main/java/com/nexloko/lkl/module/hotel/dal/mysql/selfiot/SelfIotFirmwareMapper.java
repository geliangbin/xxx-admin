package com.nexloko.lkl.module.hotel.dal.mysql.selfiot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotFirmwareDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface SelfIotFirmwareMapper extends BaseMapperX<SelfIotFirmwareDO> {
    default SelfIotFirmwareDO selectEnabledById(Long id) {
        if (id == null) return null;
        return selectOne(new LambdaQueryWrapper<SelfIotFirmwareDO>()
                .eq(SelfIotFirmwareDO::getId, id)
                .eq(SelfIotFirmwareDO::getStatus, 0)
                .eq(SelfIotFirmwareDO::getDeleted, false)
                .last("LIMIT 1"));
    }


    default List<SelfIotFirmwareDO> selectEnabledByDeviceType(Integer deviceType) {
        return selectList(new LambdaQueryWrapper<SelfIotFirmwareDO>()
                .eq(deviceType != null, SelfIotFirmwareDO::getDeviceType, deviceType)
                .eq(SelfIotFirmwareDO::getStatus, 0)
                .eq(SelfIotFirmwareDO::getDeleted, false)
                .orderByDesc(SelfIotFirmwareDO::getId));
    }
}
