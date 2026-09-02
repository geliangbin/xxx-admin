package com.nexloko.lkl.module.hotel.service.selfiot;

import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 自有 IoT 网关拓扑服务。
 *
 * <p>拓扑关系以 deviceId 为主键语义，但在酒店设备管理场景中 room bind 是必需业务上下文：
 * 网关需要明确安装房间，子设备需要明确所属房间；二者可处于同一门店的不同房间。
 * 这样同一网关既能绑定一个或多个门锁，也能绑定取电、门禁、梯禁、485 等其它网关子设备。</p>
 */
public interface SelfIotGatewayTopologyService {

    /**
     * 房间绑定流程建立拓扑。门锁按 BLE_DIRECT 处理，其它设备只建立逻辑拓扑，
     * 不把所有子设备误当成 F004 门锁直连槽位。
     */
    void ensureTopologyForBind(RoomDeviceBindDO childBind, RoomDeviceBindDO gatewayBind);

    /**
     * 设备管理流程建立通用逻辑拓扑。酒店设备管理要求 childBind/gatewayBind 均存在，
     * 且 childBind.roomId 非空，避免生成无业务房间归属的拓扑记录。
     */
    void ensureLogicalTopology(DeviceDO childDevice, DeviceDO gatewayDevice,
                               RoomDeviceBindDO childBind, RoomDeviceBindDO gatewayBind);

    void deleteTopologyByChildBindId(Long childBindId, String updater);

    void deleteTopologyByChildDeviceId(Long childDeviceId, String updater);

    SelfIotGatewayTopologyDO getActiveByChildDeviceId(Long childDeviceId);

    /**
     * 批量查询一组设备作为网关或子设备时涉及的有效拓扑，用于设备列表批量组装，避免 N+1。
     */
    List<SelfIotGatewayTopologyDO> listActiveByDeviceIds(List<Long> deviceIds);

    List<SelfIotGatewayTopologyDO> listActiveChildrenByGatewayDeviceId(Long gatewayDeviceId);

    /** 查询指定网关的全部绑定生命周期，包括已经解绑的逻辑删除记录。 */
    List<SelfIotGatewayTopologyDO> listHistoryByGatewayDeviceId(Long gatewayDeviceId);

    boolean hasActiveTopologyForDevice(Long deviceId);

    void reportGatewaySnapshot(String gatewayMac, Map<String, Object> payload, LocalDateTime reportTime);

    void reportChildRuntimeStatus(String gatewayMac, String childMac, Integer directIndex,
                                  Integer onlineStatus, Integer directConnectStatus, Integer signalStrength,
                                  String lastBroadcastHex, String eventType, String eventName,
                                  Map<String, Object> payload, LocalDateTime reportTime);
}
