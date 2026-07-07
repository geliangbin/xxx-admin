package com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind;

import java.time.LocalDateTime;
import java.util.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import org.apache.ibatis.annotations.Mapper;
import com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.*;

/**
 * 房间设备当前绑定 Mapper
 *
 * @author 耐克斯
 */
@Mapper
public interface RoomDeviceBindMapper extends BaseMapperX<RoomDeviceBindDO> {

    default PageResult<RoomDeviceBindDO> selectPage(RoomDeviceBindPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<RoomDeviceBindDO>()
                .eqIfPresent(RoomDeviceBindDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(RoomDeviceBindDO::getRoomId, reqVO.getRoomId())
                .eqIfPresent(RoomDeviceBindDO::getBuildId, reqVO.getBuildId())
                .eqIfPresent(RoomDeviceBindDO::getFloorId, reqVO.getFloorId())
                .eqIfPresent(RoomDeviceBindDO::getDeviceId, reqVO.getDeviceId())
                .eqIfPresent(RoomDeviceBindDO::getDeviceMac, reqVO.getDeviceMac())
                .eqIfPresent(RoomDeviceBindDO::getDeviceSn, reqVO.getDeviceSn())
                .eqIfPresent(RoomDeviceBindDO::getDeviceType, reqVO.getDeviceType())
                .likeIfPresent(RoomDeviceBindDO::getProductName, reqVO.getProductName())
                .eqIfPresent(RoomDeviceBindDO::getBindRole, reqVO.getBindRole())
                .eqIfPresent(RoomDeviceBindDO::getPositionNo, reqVO.getPositionNo())
                .eqIfPresent(RoomDeviceBindDO::getPrimaryFlag, reqVO.getPrimaryFlag())
                .betweenIfPresent(RoomDeviceBindDO::getBindTime, reqVO.getBindTime())
                .eqIfPresent(RoomDeviceBindDO::getOperatorId, reqVO.getOperatorId())
                .likeIfPresent(RoomDeviceBindDO::getOperatorName, reqVO.getOperatorName())
                .eqIfPresent(RoomDeviceBindDO::getOperatorPhone, reqVO.getOperatorPhone())
                .eqIfPresent(RoomDeviceBindDO::getRemark, reqVO.getRemark())
                .betweenIfPresent(RoomDeviceBindDO::getCreateTime, reqVO.getCreateTime())
                .eqIfPresent(RoomDeviceBindDO::getActiveDeviceId, reqVO.getActiveDeviceId())
                .eqIfPresent(RoomDeviceBindDO::getActiveDeviceMac, reqVO.getActiveDeviceMac())
                .eqIfPresent(RoomDeviceBindDO::getActiveRoomId, reqVO.getActiveRoomId())
                .eqIfPresent(RoomDeviceBindDO::getActiveBindRole, reqVO.getActiveBindRole())
                .eqIfPresent(RoomDeviceBindDO::getActivePositionNo, reqVO.getActivePositionNo())
                .orderByDesc(RoomDeviceBindDO::getId));
    }

    default RoomDeviceBindDO selectActiveByDeviceId(Long deviceId) {
        if (deviceId == null) {
            return null;
        }

        return selectOne(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getDeviceId, deviceId)
                .eq(RoomDeviceBindDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    default RoomDeviceBindDO selectActiveByDeviceMac(String deviceMac) {
        if (deviceMac == null || deviceMac.trim().isEmpty()) {
            return null;
        }

        return selectOne(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getDeviceMac, normalizeMac(deviceMac))
                .eq(RoomDeviceBindDO::getDeleted, false)
                .last("LIMIT 1"));
    }


    /**
     * 告警识别专用：按门店 + 设备 MAC 查询当前有效绑定。
     *
     * <p>不能只按 deviceMac 查询，否则多门店共库或历史数据残留时，可能串门店误判飞房。</p>
     */
    default RoomDeviceBindDO selectActiveByStoreIdAndDeviceMac(Long storeId, String deviceMac) {
        if (storeId == null || deviceMac == null || deviceMac.trim().isEmpty()) {
            return null;
        }

        return selectOne(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .eq(RoomDeviceBindDO::getDeviceMac, normalizeMac(deviceMac))
                .eq(RoomDeviceBindDO::getDeleted, false)
                .orderByDesc(RoomDeviceBindDO::getId)
                .last("LIMIT 1"));
    }

    /**
     * 告警识别专用：按门店 + 设备 ID 查询当前有效绑定。
     */
    default RoomDeviceBindDO selectActiveByStoreIdAndDeviceId(Long storeId, Long deviceId) {
        if (storeId == null || deviceId == null) {
            return null;
        }

        return selectOne(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .eq(RoomDeviceBindDO::getDeviceId, deviceId)
                .eq(RoomDeviceBindDO::getDeleted, false)
                .orderByDesc(RoomDeviceBindDO::getId)
                .last("LIMIT 1"));
    }

    default RoomDeviceBindDO selectActiveByRoomRolePosition(Long storeId,
                                                            Long roomId,
                                                            String bindRole,
                                                            Integer positionNo) {
        if (storeId == null || roomId == null || bindRole == null || bindRole.trim().isEmpty()) {
            return null;
        }

        return selectOne(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .eq(RoomDeviceBindDO::getRoomId, roomId)
                .eq(RoomDeviceBindDO::getBindRole, bindRole.trim())
                .eq(RoomDeviceBindDO::getPositionNo, positionNo == null ? 1 : positionNo)
                .eq(RoomDeviceBindDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    default RoomDeviceBindDO selectMasterLockByRoomId(Long storeId, Long roomId) {
        return selectActiveByRoomRolePosition(storeId, roomId, "MASTER_LOCK", 1);
    }

    default boolean existsMasterLockByRoomId(Long storeId, Long roomId) {
        return selectMasterLockByRoomId(storeId, roomId) != null;
    }

    default List<RoomDeviceBindDO> selectActiveListByRoomId(Long storeId, Long roomId) {
        if (storeId == null || roomId == null) {
            return Collections.emptyList();
        }

        return selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .eq(RoomDeviceBindDO::getRoomId, roomId)
                .eq(RoomDeviceBindDO::getDeleted, false)
                .orderByAsc(RoomDeviceBindDO::getBindRole)
                .orderByAsc(RoomDeviceBindDO::getPositionNo));
    }

    default List<RoomDeviceBindDO> selectActiveListByStoreId(Long storeId) {
        if (storeId == null) {
            return Collections.emptyList();
        }

        return selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .eq(RoomDeviceBindDO::getDeleted, false)
                .orderByAsc(RoomDeviceBindDO::getRoomId)
                .orderByAsc(RoomDeviceBindDO::getBindRole)
                .orderByAsc(RoomDeviceBindDO::getPositionNo));
    }

    default int logicDeleteById(Long id, String updater) {
        if (id == null) {
            return 0;
        }

        return update(null, new LambdaUpdateWrapper<RoomDeviceBindDO>()
                .set(RoomDeviceBindDO::getDeleted, true)
                .set(RoomDeviceBindDO::getUpdater, updater)
                .set(RoomDeviceBindDO::getUpdateTime, LocalDateTime.now())
                .eq(RoomDeviceBindDO::getId, id)
                .eq(RoomDeviceBindDO::getDeleted, false));
    }

    static String normalizeMac(String mac) {
        if (mac == null) {
            return null;
        }
        return mac.trim()
                .replace(":", "")
                .replace("-", "")
                .replace(" ", "")
                .toUpperCase();
    }



default RoomDeviceBindDO selectActiveByRoomDeviceType(Long storeId, Long roomId, Integer deviceType) {
    if (storeId == null || roomId == null || deviceType == null) {
        return null;
    }
    return selectOne(new LambdaQueryWrapper<RoomDeviceBindDO>()
            .eq(RoomDeviceBindDO::getStoreId, storeId)
            .eq(RoomDeviceBindDO::getRoomId, roomId)
            .eq(RoomDeviceBindDO::getDeviceType, deviceType)
            .eq(RoomDeviceBindDO::getDeleted, false)
            .last("LIMIT 1"));
}

default RoomDeviceBindDO selectActiveGatewayByRoom(Long storeId, Long roomId) {
    if (storeId == null || roomId == null) {
        return null;
    }
    return selectOne(new LambdaQueryWrapper<RoomDeviceBindDO>()
            .eq(RoomDeviceBindDO::getStoreId, storeId)
            .eq(RoomDeviceBindDO::getRoomId, roomId)
            .eq(RoomDeviceBindDO::getBindRole, "GATEWAY")
            .eq(RoomDeviceBindDO::getDeviceType, 7)
            .eq(RoomDeviceBindDO::getDeleted, false)
            .orderByDesc(RoomDeviceBindDO::getPrimaryFlag)
            .orderByAsc(RoomDeviceBindDO::getPositionNo)
            .last("LIMIT 1"));
}

default RoomDeviceBindDO selectActiveGatewayByBindId(Long storeId, Long roomId, Long gatewayBindId) {
    if (storeId == null || roomId == null || gatewayBindId == null) {
        return null;
    }
    return selectOne(new LambdaQueryWrapper<RoomDeviceBindDO>()
            .eq(RoomDeviceBindDO::getId, gatewayBindId)
            .eq(RoomDeviceBindDO::getStoreId, storeId)
            .eq(RoomDeviceBindDO::getRoomId, roomId)
            .eq(RoomDeviceBindDO::getBindRole, "GATEWAY")
            .eq(RoomDeviceBindDO::getDeviceType, 7)
            .eq(RoomDeviceBindDO::getDeleted, false)
            .last("LIMIT 1"));
}

default Long countActiveChildrenByGatewayBindId(Long gatewayBindId) {
    if (gatewayBindId == null) {
        return 0L;
    }
    return selectCount(new LambdaQueryWrapper<RoomDeviceBindDO>()
            .eq(RoomDeviceBindDO::getGatewayBindId, gatewayBindId)
            .eq(RoomDeviceBindDO::getDeleted, false));
}

default List<RoomDeviceBindDO> selectActiveChildrenByGatewayBindId(Long gatewayBindId) {
    if (gatewayBindId == null) {
        return Collections.emptyList();
    }
    return selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
            .eq(RoomDeviceBindDO::getGatewayBindId, gatewayBindId)
            .eq(RoomDeviceBindDO::getDeleted, false)
            .orderByAsc(RoomDeviceBindDO::getDeviceType)
            .orderByAsc(RoomDeviceBindDO::getPositionNo));
}

default RoomDeviceBindDO selectActiveBeancommByRoomType(Long storeId, Long roomId, Integer deviceType) {
    if (storeId == null || roomId == null || deviceType == null) {
        return null;
    }
    return selectOne(new LambdaQueryWrapper<RoomDeviceBindDO>()
            .eq(RoomDeviceBindDO::getStoreId, storeId)
            .eq(RoomDeviceBindDO::getRoomId, roomId)
            .eq(RoomDeviceBindDO::getDeviceType, deviceType)
            .eq(RoomDeviceBindDO::getDeleted, false)
            .and(w -> w.eq(RoomDeviceBindDO::getBeancommSyncStatus, 1)
                    .or().isNotNull(RoomDeviceBindDO::getBeancommMac)
                    .or().isNotNull(RoomDeviceBindDO::getBeancommDeviceType))
            .last("LIMIT 1"));
}

}