package com.nexloko.lkl.module.hotel.dal.mysql.iot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceGroupRelDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * IoT 设备与设备分组关联 Mapper
 *
 * 负责维护设备与设备分组之间的多对多关系。
 */
@Mapper
public interface IotDeviceGroupRelMapper extends BaseMapperX<IotDeviceGroupRelDO> {

    /**
     * 根据设备 ID 查询所属分组 ID 列表
     *
     * @param deviceId 设备 ID
     * @return 分组 ID 列表
     */
    default List<Long> selectGroupIdsByDeviceId(Long deviceId) {
        if (deviceId == null) {
            return Collections.emptyList();
        }

        return selectList(
                new LambdaQueryWrapper<IotDeviceGroupRelDO>()
                        .eq(IotDeviceGroupRelDO::getDeviceId, deviceId)
        )
                .stream()
                .map(IotDeviceGroupRelDO::getGroupId)
                .collect(Collectors.toList());
    }

    /**
     * 根据设备 ID 删除设备与分组的关联关系
     *
     * @param deviceId 设备 ID
     */
    default void deleteByDeviceId(Long deviceId) {
        if (deviceId == null) {
            return;
        }

        delete(
                new LambdaQueryWrapper<IotDeviceGroupRelDO>()
                        .eq(IotDeviceGroupRelDO::getDeviceId, deviceId)
        );
    }

    /**
     * 统计指定分组关联的设备数量
     *
     * @param groupId 分组 ID
     * @return 关联设备数量
     */
    default long countByGroupId(Long groupId) {
        if (groupId == null) {
            return 0;
        }

        Long count = selectCount(
                new LambdaQueryWrapper<IotDeviceGroupRelDO>()
                        .eq(IotDeviceGroupRelDO::getGroupId, groupId)
        );

        return count == null ? 0 : count;
    }

}
