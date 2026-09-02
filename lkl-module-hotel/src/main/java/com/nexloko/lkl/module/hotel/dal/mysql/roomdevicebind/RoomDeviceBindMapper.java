package com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomDeviceBindPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * 房间设备当前绑定 Mapper。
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
                .eqIfPresent(RoomDeviceBindDO::getDeviceMac, normalizeMac(reqVO.getDeviceMac()))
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
                .eq(RoomDeviceBindDO::getDeleted, false)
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

    /** 告警识别专用：按门店 + 设备 MAC 查询当前有效绑定，避免跨门店串数据。 */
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

    /** 告警识别专用：按门店 + 设备 ID 查询当前有效绑定。 */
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

    default RoomDeviceBindDO selectActiveByRoomRolePosition(Long storeId, Long roomId, String bindRole, Integer positionNo) {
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

    default RoomDeviceBindDO selectDevcieByRoomId(Long storeId, Long roomId,String  bindRole) {
        return selectActiveByRoomRolePosition(storeId, roomId, bindRole, 1);
    }

    default boolean existsMasterLockByRoomId(Long storeId, Long roomId) {
        return selectMasterLockByRoomId(storeId, roomId) != null;
    }

    /**
     * 统计房间当前有效设备绑定数量。
     *
     * <p>房间删除保护专用：必须同时限定 storeId、roomId、deleted=false，
     * 防止跨门店数据或历史解绑记录误判。</p>
     */
    default Long countActiveByRoomId(Long storeId, Long roomId) {
        if (storeId == null || roomId == null) {
            return 0L;
        }
        return selectCount(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .eq(RoomDeviceBindDO::getRoomId, roomId)
                .eq(RoomDeviceBindDO::getDeleted, false));
    }

    default boolean existsActiveByRoomId(Long storeId, Long roomId) {
        Long count = countActiveByRoomId(storeId, roomId);
        return count != null && count > 0;
    }

    default List<RoomDeviceBindDO> selectActiveListByRoomId(Long storeId, Long roomId) {
        if (storeId == null || roomId == null) {
            return Collections.emptyList();
        }
        return selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .eq(RoomDeviceBindDO::getRoomId, roomId)
                .eq(RoomDeviceBindDO::getDeleted, false)
                // 房间详情中必须先看到网关/主设备，再看门锁、取电开关等子设备，操作路径更直观。
                .last("ORDER BY CASE WHEN device_type = 7 OR bind_role = 'GATEWAY' THEN 0 ELSE 1 END ASC, position_no ASC, device_type ASC, id ASC"));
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

    /**
     * 子设备跨房间挂载时的命令路由：只校验同门店 + 指定网关绑定ID，不要求网关与子设备同房间。
     */
    default RoomDeviceBindDO selectActiveGatewayByStoreAndBindId(Long storeId, Long gatewayBindId) {
        if (storeId == null || gatewayBindId == null) {
            return null;
        }
        return selectOne(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getId, gatewayBindId)
                .eq(RoomDeviceBindDO::getStoreId, storeId)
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
                .and(w -> w.eq(RoomDeviceBindDO::getBindSource, 2)
                        .or().eq(RoomDeviceBindDO::getBeancommSyncStatus, 1)
                        .or().isNotNull(RoomDeviceBindDO::getBeancommMac)
                        .or().isNotNull(RoomDeviceBindDO::getBeancommDeviceType))
                .last("LIMIT 1"));
    }

    default RoomDeviceBindDO selectActiveBeancommByRoom(Long storeId, Long roomId) {
        if (storeId == null || roomId == null) {
            return null;
        }
        return selectOne(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .eq(RoomDeviceBindDO::getRoomId, roomId)
                .eq(RoomDeviceBindDO::getDeleted, false)
                .and(w -> w.eq(RoomDeviceBindDO::getBindSource, 2)
                        .or().eq(RoomDeviceBindDO::getBeancommSyncStatus, 1)
                        .or().isNotNull(RoomDeviceBindDO::getBeancommMac)
                        .or().isNotNull(RoomDeviceBindDO::getBeancommDeviceType))
                .last("LIMIT 1"));
    }

    static String normalizeMac(String mac) {
        if (mac == null) {
            return null;
        }
        return mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }
}
