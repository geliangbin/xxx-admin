package com.nexloko.lkl.module.hotel.dal.mysql.devicemodel;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.devicemodel.vo.DeviceModelPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicemodel.DeviceModelDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 设备型号 Mapper。
 */
@Mapper
public interface DeviceModelMapper extends BaseMapperX<DeviceModelDO> {

    default PageResult<DeviceModelDO> selectPage(DeviceModelPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<DeviceModelDO>()
                .likeIfPresent(DeviceModelDO::getProductName, reqVO.getProductName())
                .eqIfPresent(DeviceModelDO::getDeviceType, reqVO.getDeviceType())
                .eqIfPresent(DeviceModelDO::getProtocolVersion, normalizeVersion(reqVO.getProtocolVersion()))
                .eqIfPresent(DeviceModelDO::getHardwareVersion, normalizeVersion(reqVO.getHardwareVersion()))
                .eqIfPresent(DeviceModelDO::getDeviceLevel, reqVO.getDeviceLevel())
                .eqIfPresent(DeviceModelDO::getParentRequired, reqVO.getParentRequired())
                .eqIfPresent(DeviceModelDO::getParentDeviceType, reqVO.getParentDeviceType())
                .eqIfPresent(DeviceModelDO::getRoomBindable, reqVO.getRoomBindable())
                .eqIfPresent(DeviceModelDO::getControlChannelDefault, reqVO.getControlChannelDefault())
                .eqIfPresent(DeviceModelDO::getHardwareConfig, reqVO.getHardwareConfig())
                .eqIfPresent(DeviceModelDO::getFunctionDesc, reqVO.getFunctionDesc())
                .eqIfPresent(DeviceModelDO::getStatus, reqVO.getStatus())
                .eqIfPresent(DeviceModelDO::getRemark, reqVO.getRemark())
                .eq(DeviceModelDO::getDeleted, false)
                .betweenIfPresent(DeviceModelDO::getCreateTime, reqVO.getCreateTime())
                .orderByAsc(DeviceModelDO::getDeviceType)
                .orderByAsc(DeviceModelDO::getHardwareVersion)
                .orderByDesc(DeviceModelDO::getId));
    }

    /**
     * 绑定设备时使用的型号白名单查询。
     */
    default DeviceModelDO selectByTypeProtocolHardware(Integer deviceType, String protocolVersion, String hardwareVersion) {
        if (deviceType == null || protocolVersion == null || protocolVersion.trim().isEmpty()
                || hardwareVersion == null || hardwareVersion.trim().isEmpty()) {
            return null;
        }
        return selectOne(new LambdaQueryWrapperX<DeviceModelDO>()
                .eq(DeviceModelDO::getDeviceType, deviceType)
                .eq(DeviceModelDO::getProtocolVersion, normalizeVersion(protocolVersion))
                .eq(DeviceModelDO::getHardwareVersion, normalizeVersion(hardwareVersion))
                .eq(DeviceModelDO::getStatus, 1)
                .eq(DeviceModelDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    static String normalizeVersion(String value) {
        return value == null ? null : value.trim().replace("0x", "").replace("0X", "").toUpperCase();
    }
}
