package com.nexloko.lkl.module.hotel.dal.mysql.devicebindrecord;

import java.util.*;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicebindrecord.DeviceBindRecordDO;
import org.apache.ibatis.annotations.Mapper;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.*;

/**
 * 设备绑定历史记录 Mapper
 *
 * @author 耐克斯
 */
@Mapper
public interface DeviceBindRecordMapper extends BaseMapperX<DeviceBindRecordDO> {

    default PageResult<DeviceBindRecordDO> selectPage(DeviceBindRecordPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<DeviceBindRecordDO>()
                .eqIfPresent(DeviceBindRecordDO::getDeviceId, reqVO.getDeviceId())
                .eqIfPresent(DeviceBindRecordDO::getDeviceMac, reqVO.getDeviceMac())
                .eqIfPresent(DeviceBindRecordDO::getDeviceType, reqVO.getDeviceType())
                .likeIfPresent(DeviceBindRecordDO::getProductName, reqVO.getProductName())
                .eqIfPresent(DeviceBindRecordDO::getActionType, reqVO.getActionType())
                .eqIfPresent(DeviceBindRecordDO::getOldStoreId, reqVO.getOldStoreId())
                .eqIfPresent(DeviceBindRecordDO::getOldRoomId, reqVO.getOldRoomId())
                .eqIfPresent(DeviceBindRecordDO::getOldBuildId, reqVO.getOldBuildId())
                .eqIfPresent(DeviceBindRecordDO::getOldFloorId, reqVO.getOldFloorId())
                .eqIfPresent(DeviceBindRecordDO::getNewStoreId, reqVO.getNewStoreId())
                .eqIfPresent(DeviceBindRecordDO::getNewRoomId, reqVO.getNewRoomId())
                .eqIfPresent(DeviceBindRecordDO::getNewBuildId, reqVO.getNewBuildId())
                .eqIfPresent(DeviceBindRecordDO::getNewFloorId, reqVO.getNewFloorId())
                .eqIfPresent(DeviceBindRecordDO::getBindRole, reqVO.getBindRole())
                .eqIfPresent(DeviceBindRecordDO::getPositionNo, reqVO.getPositionNo())
                .eqIfPresent(DeviceBindRecordDO::getPrimaryFlag, reqVO.getPrimaryFlag())
                .eqIfPresent(DeviceBindRecordDO::getOperatorId, reqVO.getOperatorId())
                .likeIfPresent(DeviceBindRecordDO::getOperatorName, reqVO.getOperatorName())
                .eqIfPresent(DeviceBindRecordDO::getOperatorPhone, reqVO.getOperatorPhone())
                .eqIfPresent(DeviceBindRecordDO::getRemark, reqVO.getRemark())
                .betweenIfPresent(DeviceBindRecordDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(DeviceBindRecordDO::getId));
    }

}