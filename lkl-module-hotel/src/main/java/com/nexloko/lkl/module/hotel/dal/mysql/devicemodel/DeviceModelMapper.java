package com.nexloko.lkl.module.hotel.dal.mysql.devicemodel;

import java.util.*;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicemodel.DeviceModelDO;
import org.apache.ibatis.annotations.Mapper;
import com.nexloko.lkl.module.hotel.controller.admin.devicemodel.vo.*;

/**
 * 设备型号 Mapper
 *
 * @author 耐克斯
 */
@Mapper
public interface DeviceModelMapper extends BaseMapperX<DeviceModelDO> {

    default PageResult<DeviceModelDO> selectPage(DeviceModelPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<DeviceModelDO>()
                .likeIfPresent(DeviceModelDO::getProductName, reqVO.getProductName())
                .eqIfPresent(DeviceModelDO::getDeviceType, reqVO.getDeviceType())
                .eqIfPresent(DeviceModelDO::getProtocolVersion, reqVO.getProtocolVersion())
                .eqIfPresent(DeviceModelDO::getHardwareVersion, reqVO.getHardwareVersion())
                .eqIfPresent(DeviceModelDO::getHardwareConfig, reqVO.getHardwareConfig())
                .eqIfPresent(DeviceModelDO::getFunctionDesc, reqVO.getFunctionDesc())
                .eqIfPresent(DeviceModelDO::getStatus, reqVO.getStatus())
                .eqIfPresent(DeviceModelDO::getRemark, reqVO.getRemark())
                .betweenIfPresent(DeviceModelDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(DeviceModelDO::getId));
    }

}