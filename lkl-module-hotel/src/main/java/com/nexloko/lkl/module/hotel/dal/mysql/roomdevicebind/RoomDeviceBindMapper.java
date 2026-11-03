package com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomDeviceBindPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * 房间设备当前绑定 Mapper。
 */
@Mapper
public interface RoomDeviceBindMapper extends BaseMapperX<RoomDeviceBindDO> {

    /**
     * Detect the legacy room-slot index: it treats every room_id=0 position gateway as
     * the same room/role/slot. The migration replaces that key with a room-only
     * functional index. This read is intentionally non-mutating.
     */
    @Select("SELECT COUNT(*) FROM information_schema.STATISTICS " +
            "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'h_room_device_bind' " +
            "AND INDEX_NAME = 'uk_active_room_role_position' AND COLUMN_NAME = 'active_room_id'")
    int countLegacyPositionSlotIndex();

    /** Exact indexed key that caused Duplicate entry '0-GATEWAY-1'. */
    @Select("SELECT COUNT(*) FROM h_room_device_bind " +
            "WHERE active_room_id = 0 AND active_bind_role = 'GATEWAY' AND active_position_no = 1")
    int countLegacyPositionSlotOccupancy();

    /** Current-read locks used only in platform emergency unbind transaction. */
    @Select("SELECT * FROM h_room_device_bind WHERE device_id = #{gatewayId} AND deleted=0 FOR UPDATE")
    List<RoomDeviceBindDO> selectActiveGatewayRowsForUpdate(@Param("gatewayId") Long gatewayId);

    @Select("SELECT * FROM h_room_device_bind WHERE deleted=0 AND id <> #{gatewayBindId} " +
            "AND (gateway_device_id=#{gatewayId} OR gateway_bind_id=#{gatewayBindId}) FOR UPDATE")
    List<RoomDeviceBindDO> selectGatewayChildRoomRoutesForUpdate(
            @Param("gatewayId") Long gatewayId, @Param("gatewayBindId") Long gatewayBindId);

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

    /**
     * 按设备主键或规范化 MAC 查询最新有效绑定。
     *
     * <p>兼容历史绑定记录 device_id 为空、MAC 中带冒号/横杠/空格，以及同一设备存在历史脏重复
     * 有效记录的情况。绑定弹窗展示位置时必须与“全局已绑定设备”查询使用相同的身份匹配规则。</p>
     */
    default RoomDeviceBindDO selectLatestActiveByDeviceIdentity(Long deviceId, String deviceMac) {
        String normalizedMac = normalizeMac(deviceMac);
        if (deviceId == null && (normalizedMac == null || normalizedMac.isEmpty())) {
            return null;
        }

        LambdaQueryWrapper<RoomDeviceBindDO> wrapper = new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getDeleted, false)
                .and(identity -> {
                    if (deviceId != null) {
                        identity.eq(RoomDeviceBindDO::getDeviceId, deviceId);
                        if (normalizedMac != null && !normalizedMac.isEmpty()) {
                            identity.or().apply(
                                    "REPLACE(REPLACE(REPLACE(UPPER(device_mac), ':', ''), '-', ''), ' ', '') = {0}",
                                    normalizedMac);
                        }
                    } else {
                        identity.apply(
                                "REPLACE(REPLACE(REPLACE(UPPER(device_mac), ':', ''), '-', ''), ' ', '') = {0}",
                                normalizedMac);
                    }
                })
                .orderByDesc(RoomDeviceBindDO::getId)
                .last("LIMIT 1");
        return selectOne(wrapper);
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

    default RoomDeviceBindDO selectActiveByRoomRolePosition(Long storeId, Long roomId, String bindRole,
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

    default RoomDeviceBindDO selectDevcieByRoomId(Long storeId, Long roomId, String bindRole) {
        return selectActiveByRoomRolePosition(storeId, roomId, bindRole, 1);
    }

    default boolean existsMasterLockByRoomId(Long storeId, Long roomId) {
        return selectMasterLockByRoomId(storeId, roomId) != null;
    }

    /**
     * 统计房间当前有效设备绑定数量。
     *
     * <p>
     * 房间删除保护专用：必须同时限定 storeId、roomId、deleted=false，
     * 防止跨门店数据或历史解绑记录误判。
     * </p>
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

    /**
     * 房态分页仅需要当前页的主门锁绑定，避免扫描整家门店的所有绑定设备。
     * 此方法是只读优化，保留原有全门店查询方法供其他业务使用。
     */
    default List<RoomDeviceBindDO> selectActiveMasterLocksByRoomIds(Long storeId, java.util.Collection<Long> roomIds) {
        if (storeId == null || roomIds == null || roomIds.isEmpty()) {
            return Collections.emptyList();
        }
        return selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .in(RoomDeviceBindDO::getRoomId, roomIds)
                .eq(RoomDeviceBindDO::getBindRole, "MASTER_LOCK")
                .eq(RoomDeviceBindDO::getDeleted, false)
                .orderByAsc(RoomDeviceBindDO::getRoomId)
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

    /**
     * 按稳定的 gateway_device_id 查询当前子设备关系。
     *
     * <p>
     * 网关允许不绑定门店/房间，此时网关没有 h_room_device_bind 记录，gateway_bind_id 也就为空；
     * 因此设备管理弹窗不能只依赖 gateway_bind_id，否则会出现设备列表已经显示“上级网关”，
     * 但进入网关绑定弹窗却看不到该子设备的情况。
     * </p>
     */
    default List<RoomDeviceBindDO> selectActiveChildrenByGatewayDeviceId(Long gatewayDeviceId) {
        if (gatewayDeviceId == null) {
            return Collections.emptyList();
        }
        return selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getGatewayDeviceId, gatewayDeviceId)
                .eq(RoomDeviceBindDO::getDeleted, false)
                .orderByAsc(RoomDeviceBindDO::getDeviceType)
                .orderByAsc(RoomDeviceBindDO::getPositionNo));
    }

    /**
     * 清空子设备的网关路由字段，但保留“设备仍绑定当前房间”的业务关系。
     *
     * <p>
     * 不能使用 {@link #updateById(Object)} 配合实体字段置 null 的方式完成解绑：
     * MyBatis-Plus 默认字段更新策略会忽略 null 值，导致 gateway_bind_id / gateway_device_id /
     * gateway_mac 实际没有被写成 NULL。该问题会造成拓扑表已删除、房间绑定表仍残留旧网关，
     * 从而出现“提示解绑成功但列表仍显示、候选列表也不出现”的假解绑。
     * </p>
     *
     * <p>
     * 这里使用 LambdaUpdateWrapper 显式 SET NULL，并带上旧关系条件，避免并发场景下误清除
     * 已经被重新绑定到其它网关的关系。
     * </p>
     *
     * @param childBindId             子设备当前房间绑定 ID
     * @param expectedGatewayDeviceId 解绑前记录中的 gateway_device_id，可为空（历史数据）
     * @param expectedGatewayBindId   解绑前记录中的 gateway_bind_id，可为空
     * @return 受影响行数
     */
    default int clearGatewayRelation(Long childBindId,
            Long expectedGatewayDeviceId,
            Long expectedGatewayBindId) {
        if (childBindId == null) {
            return 0;
        }
        if (expectedGatewayDeviceId == null && expectedGatewayBindId == null) {
            return 0;
        }

        LambdaUpdateWrapper<RoomDeviceBindDO> update = new LambdaUpdateWrapper<RoomDeviceBindDO>()
                .set(RoomDeviceBindDO::getGatewayBindId, null)
                .set(RoomDeviceBindDO::getGatewayDeviceId, null)
                .set(RoomDeviceBindDO::getGatewayMac, null)
                .set(RoomDeviceBindDO::getUpdateTime, LocalDateTime.now())
                .eq(RoomDeviceBindDO::getId, childBindId)
                .eq(RoomDeviceBindDO::getDeleted, false);

        if (expectedGatewayDeviceId != null) {
            update.eq(RoomDeviceBindDO::getGatewayDeviceId, expectedGatewayDeviceId);
        } else {
            update.isNull(RoomDeviceBindDO::getGatewayDeviceId);
        }

        if (expectedGatewayBindId != null) {
            update.eq(RoomDeviceBindDO::getGatewayBindId, expectedGatewayBindId);
        } else {
            update.isNull(RoomDeviceBindDO::getGatewayBindId);
        }

        return update(null, update);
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

    /**
     * 查询门店网关列表（room_id 为 0 的网关绑定记录）
     */
    default List<RoomDeviceBindDO> selectActiveStoreGateways(Long storeId) {
        if (storeId == null) {
            return Collections.emptyList();
        }
        return selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .and(w -> w.eq(RoomDeviceBindDO::getRoomId, 0L).or().isNull(RoomDeviceBindDO::getRoomId))
                .eq(RoomDeviceBindDO::getDeviceType, 7)
                .eq(RoomDeviceBindDO::getBindRole, "GATEWAY")
                .eq(RoomDeviceBindDO::getDeleted, false)
                .orderByAsc(RoomDeviceBindDO::getPosition));
    }

    static String normalizeMac(String mac) {
        if (mac == null) {
            return null;
        }
        return mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }
}