package com.nexloko.lkl.module.hotel.dal.mysql.iot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceTypeDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

/** 设备类型主数据 Mapper。 */
@Mapper
public interface IotDeviceTypeMapper extends BaseMapperX<IotDeviceTypeDO> {

    default IotDeviceTypeDO selectByTypeCode(Integer typeCode) {
        if (typeCode == null) {
            return null;
        }
        return selectOne(new LambdaQueryWrapper<IotDeviceTypeDO>()
                .eq(IotDeviceTypeDO::getTypeCode, typeCode)
                .eq(IotDeviceTypeDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    default IotDeviceTypeDO selectByTypeName(String typeName) {
        if (typeName == null || typeName.trim().isEmpty()) {
            return null;
        }
        return selectOne(new LambdaQueryWrapper<IotDeviceTypeDO>()
                .eq(IotDeviceTypeDO::getTypeName, typeName.trim())
                .eq(IotDeviceTypeDO::getDeleted, false)
                .last("LIMIT 1"));
    }


    default List<IotDeviceTypeDO> selectByTypeCodes(Collection<Integer> typeCodes) {
        if (typeCodes == null || typeCodes.isEmpty()) {
            return Collections.emptyList();
        }
        return selectList(new LambdaQueryWrapper<IotDeviceTypeDO>()
                .in(IotDeviceTypeDO::getTypeCode, typeCodes)
                .eq(IotDeviceTypeDO::getDeleted, false));
    }

    default List<IotDeviceTypeDO> selectEnabledList() {
        return selectList(new LambdaQueryWrapper<IotDeviceTypeDO>()
                .eq(IotDeviceTypeDO::getDeleted, false)
                .eq(IotDeviceTypeDO::getStatus, 1)
                .orderByAsc(IotDeviceTypeDO::getSort)
                .orderByAsc(IotDeviceTypeDO::getTypeCode));
    }
}
