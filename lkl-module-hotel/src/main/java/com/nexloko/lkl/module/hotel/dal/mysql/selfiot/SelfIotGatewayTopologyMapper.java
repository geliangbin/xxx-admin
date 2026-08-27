package com.nexloko.lkl.module.hotel.dal.mysql.selfiot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * 自有 IoT 网关拓扑 Mapper。
 */
@Mapper
public interface SelfIotGatewayTopologyMapper extends BaseMapperX<SelfIotGatewayTopologyDO> {

    /**
     * 统计房间当前有效自有 IoT 网关拓扑数量。
     *
     * <p>正常情况下拓扑应由有效的 h_room_device_bind 派生；这里作为删除房间时的
     * 防御性兜底，避免历史异常数据留下有效拓扑后把房间直接删除。</p>
     */
    default Long countActiveByRoomId(Long storeId, Long roomId) {
        if (storeId == null || roomId == null) {
            return 0L;
        }
        return selectCount(new LambdaQueryWrapper<SelfIotGatewayTopologyDO>()
                .eq(SelfIotGatewayTopologyDO::getStoreId, storeId)
                .eq(SelfIotGatewayTopologyDO::getRoomId, roomId)
                .eq(SelfIotGatewayTopologyDO::getDeleted, false));
    }

    default boolean existsActiveByRoomId(Long storeId, Long roomId) {
        Long count = countActiveByRoomId(storeId, roomId);
        return count != null && count > 0;
    }

    default SelfIotGatewayTopologyDO selectActiveByChildBindId(Long childBindId) {
        if (childBindId == null) {
            return null;
        }
        return selectOne(new LambdaQueryWrapper<SelfIotGatewayTopologyDO>()
                .eq(SelfIotGatewayTopologyDO::getChildBindId, childBindId)
                .eq(SelfIotGatewayTopologyDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    default SelfIotGatewayTopologyDO selectActiveByGatewayAndDirectIndex(Long gatewayBindId, Integer directIndex) {
        if (gatewayBindId == null || directIndex == null) {
            return null;
        }
        return selectOne(new LambdaQueryWrapper<SelfIotGatewayTopologyDO>()
                .eq(SelfIotGatewayTopologyDO::getGatewayBindId, gatewayBindId)
                .eq(SelfIotGatewayTopologyDO::getDirectIndex, directIndex)
                .eq(SelfIotGatewayTopologyDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    default SelfIotGatewayTopologyDO selectActiveByGatewayChildMac(String gatewayMac, String childMac) {
        String gateway = normalizeMac(gatewayMac);
        String child = normalizeMac(childMac);
        if (gateway == null || child == null) {
            return null;
        }
        return selectOne(new LambdaQueryWrapper<SelfIotGatewayTopologyDO>()
                .eq(SelfIotGatewayTopologyDO::getGatewayMac, gateway)
                .eq(SelfIotGatewayTopologyDO::getChildMac, child)
                .eq(SelfIotGatewayTopologyDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    default List<SelfIotGatewayTopologyDO> selectActiveChildrenByGatewayBindId(Long gatewayBindId) {
        if (gatewayBindId == null) {
            return Collections.emptyList();
        }
        return selectList(new LambdaQueryWrapper<SelfIotGatewayTopologyDO>()
                .eq(SelfIotGatewayTopologyDO::getGatewayBindId, gatewayBindId)
                .eq(SelfIotGatewayTopologyDO::getDeleted, false)
                .orderByAsc(SelfIotGatewayTopologyDO::getDirectIndex));
    }

    default List<SelfIotGatewayTopologyDO> selectActiveChildrenByGatewayMac(String gatewayMac) {
        String gateway = normalizeMac(gatewayMac);
        if (gateway == null) {
            return Collections.emptyList();
        }
        return selectList(new LambdaQueryWrapper<SelfIotGatewayTopologyDO>()
                .eq(SelfIotGatewayTopologyDO::getGatewayMac, gateway)
                .eq(SelfIotGatewayTopologyDO::getDeleted, false)
                .orderByAsc(SelfIotGatewayTopologyDO::getDirectIndex));
    }

    default int logicDeleteByChildBindId(Long childBindId, String updater) {
        if (childBindId == null) {
            return 0;
        }
        return update(null, new LambdaUpdateWrapper<SelfIotGatewayTopologyDO>()
                .set(SelfIotGatewayTopologyDO::getDeleted, true)
                .set(SelfIotGatewayTopologyDO::getUpdater, updater)
                .set(SelfIotGatewayTopologyDO::getUpdateTime, LocalDateTime.now())
                .eq(SelfIotGatewayTopologyDO::getChildBindId, childBindId)
                .eq(SelfIotGatewayTopologyDO::getDeleted, false));
    }

    default int updateRuntimeStatus(Long id, Integer onlineStatus, Integer directConnectStatus,
                                    Integer signalStrength, String lastBroadcastHex,
                                    String lastEventType, String lastEventName, String rawJson,
                                    LocalDateTime reportTime) {
        if (id == null) {
            return 0;
        }
        LambdaUpdateWrapper<SelfIotGatewayTopologyDO> wrapper = new LambdaUpdateWrapper<SelfIotGatewayTopologyDO>()
                .set(onlineStatus != null, SelfIotGatewayTopologyDO::getOnlineStatus, onlineStatus)
                .set(directConnectStatus != null, SelfIotGatewayTopologyDO::getDirectConnectStatus, directConnectStatus)
                .set(signalStrength != null, SelfIotGatewayTopologyDO::getSignalStrength, signalStrength)
                .set(lastBroadcastHex != null, SelfIotGatewayTopologyDO::getLastBroadcastHex, lastBroadcastHex)
                .set(lastEventType != null, SelfIotGatewayTopologyDO::getLastEventType, lastEventType)
                .set(lastEventName != null, SelfIotGatewayTopologyDO::getLastEventName, lastEventName)
                .set(rawJson != null, SelfIotGatewayTopologyDO::getRawJson, rawJson)
                .set(SelfIotGatewayTopologyDO::getLastReportTime, reportTime == null ? LocalDateTime.now() : reportTime)
                .set(SelfIotGatewayTopologyDO::getLastSeenTime, LocalDateTime.now())
                .eq(SelfIotGatewayTopologyDO::getId, id)
                .eq(SelfIotGatewayTopologyDO::getDeleted, false);
        if (reportTime != null) {
            wrapper.and(w -> w.isNull(SelfIotGatewayTopologyDO::getLastReportTime)
                    .or().le(SelfIotGatewayTopologyDO::getLastReportTime, reportTime));
        }
        return update(null, wrapper);
    }

    static String normalizeMac(String mac) {
        if (mac == null) {
            return null;
        }
        String value = mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
        return value.isEmpty() ? null : value;
    }
}
