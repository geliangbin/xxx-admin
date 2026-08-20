package com.nexloko.lkl.module.hotel.service.selfiot;

import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 自有 IoT 网关拓扑服务。
 */
public interface SelfIotGatewayTopologyService {

    void ensureTopologyForBind(RoomDeviceBindDO childBind, RoomDeviceBindDO gatewayBind);

    void deleteTopologyByChildBindId(Long childBindId, String updater);

    void reportGatewaySnapshot(String gatewayMac, Map<String, Object> payload, LocalDateTime reportTime);

    void reportChildRuntimeStatus(String gatewayMac, String childMac, Integer directIndex,
                                  Integer onlineStatus, Integer directConnectStatus, Integer signalStrength,
                                  String lastBroadcastHex, String eventType, String eventName,
                                  Map<String, Object> payload, LocalDateTime reportTime);
}
