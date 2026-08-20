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

    private static final int DEVICE_TYPE_GATEWAY = 7;
    private static final int MAX_DIRECT_LOCK_SIZE = 6;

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
        int directIndex = resolveDirectIndex(childBind.getPositionNo());
        SelfIotGatewayTopologyDO topology = topologyMapper.selectActiveByChildBindId(childBind.getId());
        if (topology == null) {
            topology = new SelfIotGatewayTopologyDO();
            topology.setConfiguredFlag(1);
            topology.setDirectConnectStatus(0);
            topology.setOnlineStatus(0);
            topology.setDeleted(false);
        }
        topology.setStoreId(childBind.getStoreId());
        topology.setRoomId(childBind.getRoomId());
        topology.setGatewayBindId(gatewayBind.getId());
        topology.setGatewayDeviceId(gatewayBind.getDeviceId());
        topology.setGatewayMac(normalizeMac(gatewayBind.getDeviceMac()));
        topology.setChildBindId(childBind.getId());
        topology.setChildDeviceId(childBind.getDeviceId());
        topology.setChildMac(normalizeMac(childBind.getDeviceMac()));
        topology.setChildDeviceType(childBind.getDeviceType());
        topology.setBindRole(childBind.getBindRole());
        topology.setPositionNo(childBind.getPositionNo());
        topology.setDirectIndex(directIndex);
        topology.setLastEventType("bind");
        topology.setLastEventName("后台绑定子设备到网关");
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
    public void reportGatewaySnapshot(String gatewayMac, Map<String, Object> payload, LocalDateTime reportTime) {
        String gateway = normalizeMac(gatewayMac);
        if (StrUtil.isBlank(gateway)) {
            return;
        }
        RoomDeviceBindDO gatewayBind = roomDeviceBindMapper.selectActiveByDeviceMac(gateway);
        if (gatewayBind == null) {
            log.warn("[SelfIotTopology][网关快照忽略][未绑定网关] gatewayMac={}, payload={}", gateway, JsonUtils.toJsonString(payload));
            return;
        }
        upsertBindStatus(gatewayBind, gateway, 1, "online", null, payload, payload, reportTime);
        insertEvent(gatewayBind, gateway, "gateway_snapshot", "网关5分钟事件包", payload, reportTime);

        Integer mask = firstInteger(payload == null ? null : payload.get("bleDirectStateMask"), payload == null ? null : payload.get("bleDirectStateMaskDecimal"));
        if (mask == null) {
            return;
        }
        List<SelfIotGatewayTopologyDO> children = topologyMapper.selectActiveChildrenByGatewayBindId(gatewayBind.getId());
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
            RoomDeviceBindDO gatewayBind = roomDeviceBindMapper.selectActiveByDeviceMac(gateway);
            if (gatewayBind != null) {
                topology = topologyMapper.selectActiveByGatewayAndDirectIndex(gatewayBind.getId(), directIndex);
            }
        }
        if (topology == null) {
            log.warn("[SelfIotTopology][子设备上报未命中拓扑] gatewayMac={}, childMac={}, directIndex={}, eventType={}, payload={}",
                    gateway, child, directIndex, eventType, JsonUtils.toJsonString(payload));
            return;
        }
        topologyMapper.updateRuntimeStatus(topology.getId(), onlineStatus, directConnectStatus, signalStrength,
                normalizeHex(lastBroadcastHex), eventType, eventName, JsonUtils.toJsonString(payload), reportTime);

        RoomDeviceBindDO childBind = roomDeviceBindMapper.selectById(topology.getChildBindId());
        if (childBind != null && !Boolean.TRUE.equals(childBind.getDeleted())) {
            upsertBindStatus(childBind, gateway, onlineStatus, directConnectStatus == null ? null : directConnectStatus == 1 ? "direct_connected" : "direct_disconnected",
                    signalStrength, payload, payload, reportTime);
            insertEvent(childBind, gateway, StrUtil.blankToDefault(eventType, "gateway_child"),
                    StrUtil.blankToDefault(eventName, "网关子设备状态"), payload, reportTime);
            if (onlineStatus != null) {
                DeviceDO device = deviceMapper.selectById(childBind.getDeviceId());
                if (device != null) {
                    device.setOnlineStatus(onlineStatus);
                    deviceMapper.updateById(device);
                }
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

    private int resolveDirectIndex(Integer positionNo) {
        int position = positionNo == null ? 1 : positionNo;
        if (position < 1 || position > MAX_DIRECT_LOCK_SIZE) {
            throw new IllegalArgumentException("网关直连门锁槽位必须在1~" + MAX_DIRECT_LOCK_SIZE + "之间，当前=" + position);
        }
        return position - 1;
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
