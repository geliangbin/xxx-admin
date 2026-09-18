package com.nexloko.lkl.module.hotel.service.selfiot.impl;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceEventDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceStatusDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceEventMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceStatusMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotGatewayTopologyMapper;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotGatewayTopologyService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 自有 IoT 网关拓扑服务实现。
 *
 * <p>设计上参考岭捷 user_device 中 master_device_id / parent_id 的父子关系，
 * 但不把网关运行态塞回 h_room_device_bind，而是用独立拓扑表承接网关槽位和 BLE 直连状态。</p>
 */
@Slf4j
@Service
public class SelfIotGatewayTopologyServiceImpl implements SelfIotGatewayTopologyService {

    private static final int DEVICE_TYPE_LOCK = 1;
    private static final int DEVICE_TYPE_GATEWAY = 7;
    /** 网关 BLE 直连门锁业务容量。与 F004 编码器保持一致，避免前后端/拓扑层出现多套上限。 */
    private static final int MAX_DIRECT_LOCK_SIZE = com.nexloko.lkl.module.hotel.service.selfiot.protocol.LklGatewayBleProtocol.MAX_F004_DIRECT_LOCK_SLOTS;

    @Resource private RoomDeviceBindMapper roomDeviceBindMapper;
    @Resource private SelfIotGatewayTopologyMapper topologyMapper;
    @Resource private SelfIotDeviceStatusMapper statusMapper;
    @Resource private SelfIotDeviceEventMapper eventMapper;
    @Resource private DeviceMapper deviceMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ensureTopologyForBind(RoomDeviceBindDO childBind, RoomDeviceBindDO gatewayBind) {
        if (childBind == null || gatewayBind == null || Objects.equals(childBind.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            return;
        }
        DeviceDO childDevice = childBind.getDeviceId() == null ? null : deviceMapper.selectById(childBind.getDeviceId());
        DeviceDO gatewayDevice = gatewayBind.getDeviceId() == null ? null : deviceMapper.selectById(gatewayBind.getDeviceId());
        if (childDevice == null || gatewayDevice == null) {
            return;
        }
        boolean bleDirectLock = Objects.equals(childBind.getDeviceType(), DEVICE_TYPE_LOCK);
        Integer directIndex = bleDirectLock ? resolveDirectIndex(gatewayDevice.getId(), childDevice.getId()) : null;
        upsertTopology(childDevice, gatewayDevice, childBind, gatewayBind,
                bleDirectLock ? "BLE_DIRECT" : "LOGICAL",
                directIndex == null ? null : directIndex + 1,
                directIndex,
                "bind", "后台房间绑定建立网关子设备拓扑");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ensureTopologyForManagementBind(DeviceDO childDevice, DeviceDO gatewayDevice,
                                                RoomDeviceBindDO childBind, RoomDeviceBindDO gatewayBind) {
        if (childDevice == null || gatewayDevice == null
                || Objects.equals(childDevice.getId(), gatewayDevice.getId())
                || Objects.equals(childDevice.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            return;
        }

        boolean bleDirectLock = Objects.equals(childDevice.getDeviceType(), DEVICE_TYPE_LOCK);
        Integer directIndex = bleDirectLock ? resolveDirectIndex(gatewayDevice.getId(), childDevice.getId()) : null;
        upsertTopology(childDevice, gatewayDevice, childBind, gatewayBind,
                bleDirectLock ? "BLE_DIRECT" : "LOGICAL",
                directIndex == null ? null : directIndex + 1,
                directIndex,
                "management_bind",
                childBind == null ? "设备管理绑定未分房子设备" : "设备管理建立网关子设备拓扑");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ensureBleDirectTopologyForDebug(DeviceDO childDevice, DeviceDO gatewayDevice,
                                                RoomDeviceBindDO childBind, RoomDeviceBindDO gatewayBind,
                                                Integer slotNo) {
        if (childDevice == null || gatewayDevice == null) {
            throw new IllegalArgumentException("网关与门锁必须先入库后才能执行F0/04");
        }
        if (!Objects.equals(gatewayDevice.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            throw new IllegalArgumentException("gatewayMac对应设备不是网关(device_type=7): " + gatewayDevice.getDeviceMac());
        }
        if (!Objects.equals(childDevice.getDeviceType(), DEVICE_TYPE_LOCK)) {
            throw new IllegalArgumentException("targetMac对应设备不是门锁(device_type=1): " + childDevice.getDeviceMac());
        }
        if (slotNo == null || slotNo < 1 || slotNo > MAX_DIRECT_LOCK_SIZE) {
            throw new IllegalArgumentException("F0/04 BLE直连门锁槽位必须为1~" + MAX_DIRECT_LOCK_SIZE + "，实际=" + slotNo);
        }

        SelfIotGatewayTopologyDO currentByChild = topologyMapper.selectActiveByChildDeviceId(childDevice.getId());
        if (currentByChild != null && currentByChild.getGatewayDeviceId() != null
                && !Objects.equals(currentByChild.getGatewayDeviceId(), gatewayDevice.getId())) {
            throw new IllegalStateException("该门锁已绑定其它网关，禁止重复绑定：childMac="
                    + normalizeMac(childDevice.getDeviceMac()) + ", currentGatewayMac=" + currentByChild.getGatewayMac());
        }

        int directIndex = slotNo - 1;
        SelfIotGatewayTopologyDO currentBySlot = topologyMapper
                .selectActiveByGatewayDeviceAndDirectIndex(gatewayDevice.getId(), directIndex);
        if (currentBySlot != null && !Objects.equals(currentBySlot.getChildDeviceId(), childDevice.getId())) {
            throw new IllegalStateException("该网关槽位已被其它门锁占用：slot=" + slotNo
                    + ", occupiedChildMac=" + currentBySlot.getChildMac());
        }

        upsertTopology(childDevice, gatewayDevice, childBind, gatewayBind,
                "BLE_DIRECT", slotNo, directIndex,
                "debug_f004_bind_pending", "MQTT调试F0/04绑定待C5/01确认");
        topologyMapper.updateConfiguredFlagByChildDeviceId(childDevice.getId(), 0,
                "debug_f004_bind_pending", "MQTT调试F0/04已下发前置校验通过，等待设备回执");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ensureLogicalTopology(DeviceDO childDevice, DeviceDO gatewayDevice,
                                      RoomDeviceBindDO childBind, RoomDeviceBindDO gatewayBind) {
        if (childDevice == null || gatewayDevice == null
                || Objects.equals(childDevice.getId(), gatewayDevice.getId())
                || Objects.equals(childDevice.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            return;
        }

        // 网关门店/房间归属是业务位置属性，不是设备父子拓扑的技术前置条件。
        upsertTopology(childDevice, gatewayDevice, childBind, gatewayBind,
                "LOGICAL", null, null, "management_bind", "设备管理建立网关子设备逻辑拓扑");
    }

    private void upsertTopology(DeviceDO childDevice, DeviceDO gatewayDevice,
                                RoomDeviceBindDO childBind, RoomDeviceBindDO gatewayBind,
                                String linkMode, Integer slotNo, Integer directIndex,
                                String eventType, String eventName) {
        SelfIotGatewayTopologyDO topology = topologyMapper.selectActiveByChildDeviceId(childDevice.getId());
        boolean newRelation = topology == null;
        if (newRelation) {
            topology = new SelfIotGatewayTopologyDO();
            topology.setConfiguredFlag(0);
            topology.setDirectConnectStatus(0);
            topology.setOnlineStatus(0);
            topology.setDeleted(false);
        }
        topology.setStoreId(childBind == null ? (gatewayBind == null ? null : gatewayBind.getStoreId()) : childBind.getStoreId());
        topology.setRoomId(childBind == null ? null : childBind.getRoomId());
        topology.setGatewayBindId(gatewayBind == null ? null : gatewayBind.getId());
        topology.setGatewayDeviceId(gatewayDevice.getId());
        topology.setGatewayMac(normalizeMac(gatewayDevice.getDeviceMac()));
        topology.setChildBindId(childBind == null ? null : childBind.getId());
        topology.setChildDeviceId(childDevice.getId());
        topology.setChildMac(normalizeMac(childDevice.getDeviceMac()));
        topology.setChildDeviceType(childDevice.getDeviceType());
        topology.setBindRole(childBind == null ? null : childBind.getBindRole());
        topology.setPositionNo(childBind == null ? null : childBind.getPositionNo());
        boolean preservePhysicalLink = !newRelation && "LOGICAL".equals(linkMode)
                && StrUtil.isNotBlank(topology.getLinkMode()) && !"LOGICAL".equals(topology.getLinkMode());
        if (!preservePhysicalLink) {
            topology.setLinkMode(linkMode);
            // LOGICAL 只是“网关 -> 子设备”的管理关系，不代表占用了 F004/BLE 物理槽位。
            // direct_index 参与网关槽位唯一约束，因此绝不能用数据库默认值 0 代替 NULL。
            if ("LOGICAL".equals(linkMode)) {
                topology.setSlotNo(null);
                topology.setDirectIndex(null);
            } else {
                topology.setSlotNo(slotNo);
                topology.setDirectIndex(directIndex);
            }
        }
        // 建库关系不等于设备侧已经配置成功。configuredFlag 只能由已确认的配置结果/上报置为1。
        if (newRelation) {
            topology.setConfiguredFlag(0);
        }
        topology.setLastEventType(eventType);
        topology.setLastEventName(eventName);
        topology.setLastReportTime(LocalDateTime.now());
        topology.setLastSeenTime(LocalDateTime.now());
        if (topology.getId() == null) {
            topologyMapper.insert(topology);
        } else {
            topologyMapper.updateById(topology);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteTopologyByChildBindId(Long childBindId, String updater) {
        topologyMapper.logicDeleteByChildBindId(childBindId, StrUtil.blankToDefault(updater, "system"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteTopologyByChildDeviceId(Long childDeviceId, String updater) {
        topologyMapper.logicDeleteByChildDeviceId(childDeviceId, StrUtil.blankToDefault(updater, "system"));
    }

    @Override
    public SelfIotGatewayTopologyDO getActiveByChildDeviceId(Long childDeviceId) {
        return topologyMapper.selectActiveByChildDeviceId(childDeviceId);
    }


    @Override
    public List<SelfIotGatewayTopologyDO> listActiveByDeviceIds(List<Long> deviceIds) {
        if (deviceIds == null || deviceIds.isEmpty()) {
            return Collections.emptyList();
        }
        return topologyMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SelfIotGatewayTopologyDO>()
                        .eq(SelfIotGatewayTopologyDO::getDeleted, false)
                        .and(w -> w.in(SelfIotGatewayTopologyDO::getGatewayDeviceId, deviceIds)
                                .or()
                                .in(SelfIotGatewayTopologyDO::getChildDeviceId, deviceIds))
                        .orderByDesc(SelfIotGatewayTopologyDO::getId)
        );
    }

    @Override
    public List<SelfIotGatewayTopologyDO> listActiveChildrenByGatewayDeviceId(Long gatewayDeviceId) {
        return topologyMapper.selectActiveChildrenByGatewayDeviceId(gatewayDeviceId);
    }

    @Override
    public List<SelfIotGatewayTopologyDO> listHistoryByGatewayDeviceId(Long gatewayDeviceId) {
        if (gatewayDeviceId == null) {
            return Collections.emptyList();
        }
        return topologyMapper.selectHistoryByGatewayDeviceId(gatewayDeviceId);
    }

    @Override
    public boolean hasActiveTopologyForDevice(Long deviceId) {
        Long count = topologyMapper.countActiveByDeviceId(deviceId);
        return count != null && count > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reportGatewaySnapshot(String gatewayMac, Map<String, Object> payload, LocalDateTime reportTime) {
        String gateway = normalizeMac(gatewayMac);
        if (StrUtil.isBlank(gateway)) {
            return;
        }
        RoomDeviceBindDO gatewayBind = roomDeviceBindMapper.selectActiveByDeviceMac(gateway);
        DeviceDO gatewayDevice = deviceMapper.selectByDeviceMac(gateway);
        if (gatewayBind != null) {
            upsertBindStatus(gatewayBind, gateway, 1, "online", null, payload, payload, reportTime);
            insertEvent(gatewayBind, gateway, "gateway_snapshot", "网关5分钟事件包", payload, reportTime);
        } else {
            log.debug("[SelfIotTopology][网关快照][无房间绑定，按设备拓扑继续处理] gatewayMac={}", gateway);
        }
        if (gatewayDevice != null) {
            gatewayDevice.setOnlineStatus(1);
            deviceMapper.updateById(gatewayDevice);
        }

        Integer mask = firstInteger(payload == null ? null : payload.get("bleDirectStateMask"), payload == null ? null : payload.get("bleDirectStateMaskDecimal"));
        if (mask == null) {
            return;
        }
        List<SelfIotGatewayTopologyDO> children = gatewayDevice == null
                ? topologyMapper.selectActiveChildrenByGatewayMac(gateway)
                : topologyMapper.selectActiveChildrenByGatewayDeviceId(gatewayDevice.getId());
        for (SelfIotGatewayTopologyDO child : children) {
            Integer directIndex = child.getDirectIndex();
            if (directIndex == null || directIndex < 0 || directIndex > 7) {
                continue;
            }
            int online = ((mask >> directIndex) & 0x01) == 1 ? 1 : 0;
            Map<String, Object> childPayload = new LinkedHashMap<>();
            childPayload.put("source", "gatewayDirectStateMask");
            childPayload.put("gatewayMac", gateway);
            childPayload.put("directIndex", directIndex);
            childPayload.put("positionNo", child.getPositionNo());
            childPayload.put("bleDirectStateMask", mask);
            childPayload.put("onlineStatus", online);
            reportChildRuntimeStatus(gateway, child.getChildMac(), directIndex, online, online,
                    null, null, "gateway_direct_state", online == 1 ? "BLE直连在线" : "BLE直连离线",
                    childPayload, reportTime);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reportChildRuntimeStatus(String gatewayMac, String childMac, Integer directIndex,
                                         Integer onlineStatus, Integer directConnectStatus, Integer signalStrength,
                                         String lastBroadcastHex, String eventType, String eventName,
                                         Map<String, Object> payload, LocalDateTime reportTime) {
        String gateway = normalizeMac(gatewayMac);
        String child = normalizeMac(childMac);
        SelfIotGatewayTopologyDO topology = null;
        if (StrUtil.isNotBlank(gateway) && StrUtil.isNotBlank(child)) {
            topology = topologyMapper.selectActiveByGatewayChildMac(gateway, child);
        }
        if (topology == null && StrUtil.isNotBlank(gateway) && directIndex != null) {
            DeviceDO gatewayDevice = deviceMapper.selectByDeviceMac(gateway);
            if (gatewayDevice != null) {
                topology = topologyMapper.selectActiveByGatewayDeviceAndDirectIndex(gatewayDevice.getId(), directIndex);
            }
            if (topology == null) {
                RoomDeviceBindDO gatewayBind = roomDeviceBindMapper.selectActiveByDeviceMac(gateway);
                if (gatewayBind != null) {
                    topology = topologyMapper.selectActiveByGatewayAndDirectIndex(gatewayBind.getId(), directIndex);
                }
            }
        }
        if (topology == null) {
            log.warn("[SelfIotTopology][子设备上报未命中拓扑] gatewayMac={}, childMac={}, directIndex={}, eventType={}, payload={}",
                    gateway, child, directIndex, eventType, JsonUtils.toJsonString(payload));
            return;
        }
        topologyMapper.updateRuntimeStatus(topology.getId(), onlineStatus, directConnectStatus, signalStrength,
                normalizeHex(lastBroadcastHex), eventType, eventName, JsonUtils.toJsonString(payload), reportTime);

        RoomDeviceBindDO childBind = topology.getChildBindId() == null ? null : roomDeviceBindMapper.selectById(topology.getChildBindId());
        if (childBind != null && !Boolean.TRUE.equals(childBind.getDeleted())) {
            upsertBindStatus(childBind, gateway, onlineStatus, directConnectStatus == null ? null : directConnectStatus == 1 ? "direct_connected" : "direct_disconnected",
                    signalStrength, payload, payload, reportTime);
            insertEvent(childBind, gateway, StrUtil.blankToDefault(eventType, "gateway_child"),
                    StrUtil.blankToDefault(eventName, "网关子设备状态"), payload, reportTime);
        }
        if (onlineStatus != null && topology.getChildDeviceId() != null) {
            DeviceDO device = deviceMapper.selectById(topology.getChildDeviceId());
            if (device != null && !Boolean.TRUE.equals(device.getDeleted())) {
                device.setOnlineStatus(onlineStatus);
                deviceMapper.updateById(device);
            }
        }
    }

    private void upsertBindStatus(RoomDeviceBindDO bind, String gatewayMac, Integer onlineStatus, String workStatus,
                                  Integer signalStrength, Object propertyPayload, Object eventPayload, LocalDateTime reportTime) {
        if (bind == null) {
            return;
        }
        SelfIotDeviceStatusDO status = statusMapper.selectByDeviceId(bind.getDeviceId());
        if (status == null) {
            status = new SelfIotDeviceStatusDO();
            status.setDeviceId(bind.getDeviceId());
            status.setDeviceMac(bind.getDeviceMac());
            status.setDeleted(false);
        }
        status.setStoreId(bind.getStoreId());
        status.setRoomId(bind.getRoomId());
        status.setBindId(bind.getId());
        status.setGatewayDeviceId(bind.getGatewayDeviceId());
        status.setGatewayMac(normalizeMac(StrUtil.blankToDefault(gatewayMac, bind.getGatewayMac())));
        if (onlineStatus != null) {
            status.setOnlineStatus(onlineStatus);
        }
        if (StrUtil.isNotBlank(workStatus)) {
            status.setWorkStatus(workStatus);
        }
        if (signalStrength != null) {
            status.setSignalStrength(signalStrength);
        }
        if (propertyPayload != null) {
            status.setLastPropertyJson(JsonUtils.toJsonString(propertyPayload));
        }
        if (eventPayload != null) {
            status.setLastEventJson(JsonUtils.toJsonString(eventPayload));
        }
        status.setLastReportTime(reportTime == null ? LocalDateTime.now() : reportTime);
        status.setLastSeenTime(LocalDateTime.now());
        if (status.getId() == null) {
            statusMapper.insert(status);
        } else {
            statusMapper.updateById(status);
        }
    }

    private void insertEvent(RoomDeviceBindDO bind, String gatewayMac, String eventType, String eventName, Object payload, LocalDateTime reportTime) {
        if (bind == null) {
            return;
        }
        SelfIotDeviceEventDO event = new SelfIotDeviceEventDO();
        event.setDeviceId(bind.getDeviceId());
        event.setDeviceMac(bind.getDeviceMac());
        event.setStoreId(bind.getStoreId());
        event.setRoomId(bind.getRoomId());
        event.setBindId(bind.getId());
        event.setGatewayMac(normalizeMac(gatewayMac));
        event.setEventType(StrUtil.blankToDefault(eventType, "gateway_child"));
        event.setEventName(eventName);
        event.setPayloadJson(JsonUtils.toJsonString(payload == null ? Collections.emptyMap() : payload));
        event.setReportTime(reportTime == null ? LocalDateTime.now() : reportTime);
        event.setReceiveTime(LocalDateTime.now());
        event.setDeleted(false);
        eventMapper.insert(event);
    }

    /**
     * 分配网关范围内的 BLE_DIRECT 槽位。
     *
     * 房间 positionNo 是“房间内业务槽位”，不同房间都可能是 1，不能直接拿来做网关 F004 槽位。
     * F004 槽位必须在同一个 gatewayDeviceId 下全局唯一，因此优先保留当前子设备原槽位，
     * 否则从 0~19 中取第一个空闲 directIndex。
     */
    private int resolveDirectIndex(Long gatewayDeviceId, Long childDeviceId) {
        SelfIotGatewayTopologyDO current = topologyMapper.selectActiveByChildDeviceId(childDeviceId);
        if (current != null && Objects.equals(current.getGatewayDeviceId(), gatewayDeviceId)
                && "BLE_DIRECT".equals(current.getLinkMode()) && current.getDirectIndex() != null
                && current.getDirectIndex() >= 0 && current.getDirectIndex() < MAX_DIRECT_LOCK_SIZE) {
            return current.getDirectIndex();
        }
        boolean[] used = new boolean[MAX_DIRECT_LOCK_SIZE];
        for (SelfIotGatewayTopologyDO row : topologyMapper.selectActiveChildrenByGatewayDeviceId(gatewayDeviceId)) {
            if (Objects.equals(row.getChildDeviceId(), childDeviceId) || !"BLE_DIRECT".equals(row.getLinkMode())) {
                continue;
            }
            Integer index = row.getDirectIndex();
            if (index != null && index >= 0 && index < MAX_DIRECT_LOCK_SIZE) {
                used[index] = true;
            }
        }
        for (int i = 0; i < used.length; i++) {
            if (!used[i]) {
                return i;
            }
        }
        throw new IllegalStateException("当前网关F004直连门锁槽位已满，系统当前最多支持1~" + MAX_DIRECT_LOCK_SIZE + "号直连槽位");
    }

    private Integer firstInteger(Object... values) {
        if (values == null) {
            return null;
        }
        for (Object value : values) {
            Integer integer = toInteger(value);
            if (integer != null) {
                return integer;
            }
        }
        return null;
    }

    private Integer toInteger(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        String text = String.valueOf(value).trim();
        if (StrUtil.isBlank(text)) {
            return null;
        }
        try {
            if (text.startsWith("0x") || text.startsWith("0X")) {
                return Integer.parseInt(text.substring(2), 16);
            }
            if (text.matches("[0-9A-Fa-f]{2}")) {
                return Integer.parseInt(text, 16);
            }
            return Integer.parseInt(text);
        } catch (Exception ignored) {
            return null;
        }
    }

    private String normalizeHex(String hex) {
        if (hex == null) {
            return null;
        }
        String value = hex.trim().replace(" ", "").toUpperCase();
        return value.isEmpty() ? null : value;
    }

    private String normalizeMac(String mac) {
        if (mac == null) {
            return null;
        }
        String value = mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
        return value.isEmpty() ? null : value;
    }
}
