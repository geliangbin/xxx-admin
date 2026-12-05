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
 * <p>拓扑关系以 deviceId 为主键语义。网关需要明确门店/安装位置用于权限边界；
 * 子设备房间归属与网关父子拓扑解耦：子设备可以先绑定网关、后绑定房间，也可以先绑定房间、后绑定网关。
 * 这样同一网关既能绑定一个或多个门锁，也能绑定取电、门禁、梯禁、485 等其它网关子设备。</p>
 */
public interface SelfIotGatewayTopologyService {

    /**
     * 房间绑定流程建立拓扑。门锁按 BLE_DIRECT 处理，其它设备只建立逻辑拓扑，
     * 不把所有子设备误当成 F004 门锁直连槽位。
     */
    void ensureTopologyForBind(RoomDeviceBindDO childBind, RoomDeviceBindDO gatewayBind);

    /**
     * 设备管理流程建立网关拓扑。childBind 可以为空：未绑定房间的库存子设备也允许先绑定网关。
     * 门锁按 BLE_DIRECT 分配物理槽位，其它子设备按 LOGICAL 建平台拓扑。
     */
    void ensureTopologyForManagementBind(DeviceDO childDevice, DeviceDO gatewayDevice,
                                         RoomDeviceBindDO childBind, RoomDeviceBindDO gatewayBind);

    /**
     * MQTT 调试平台 F0/04 专用：按协议明确槽位建立/复用 BLE_DIRECT 待确认拓扑。
     *
     * <p>与正式业务共用同一张 h_self_iot_gateway_topology；childBind/gatewayBind 允许为空，
     * 因此库存设备也可以先完成网关级绑定，再补酒店/房间归属。该方法只建立 PENDING 拓扑，
     * configured_flag=1 仍必须等待 C5/01 成功回执后由 CommandAckMatcher 提交。</p>
     */
    void ensureBleDirectTopologyForDebug(DeviceDO childDevice, DeviceDO gatewayDevice,
                                         RoomDeviceBindDO childBind, RoomDeviceBindDO gatewayBind,
                                         Integer slotNo);

    /**
     * 保留通用逻辑拓扑入口，childBind 允许为空。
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
