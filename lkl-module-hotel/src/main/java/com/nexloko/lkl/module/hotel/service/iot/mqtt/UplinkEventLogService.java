package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceAuthDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceSessionDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceEventDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceStatusDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceAuthMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceSessionMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceEventMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceStatusMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotGatewayTopologyMapper;
import com.nexloko.lkl.module.hotel.service.iot.command.CommandAckMatcher;
import com.nexloko.lkl.module.hotel.service.iot.manage.IotDeviceProjectionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * MQTT上行事件落库、ACK匹配和运行状态更新入口。
 */
@Slf4j
@Component
public class UplinkEventLogService {

    @Resource
    private CommandAckMatcher commandAckMatcher;

    @Resource
    private SelfGatewayLockLogProjectionService lockLogProjectionService;

    @Resource
    private IotDeviceAuthMapper deviceAuthMapper;

    @Resource
    private SelfIotDeviceEventMapper eventMapper;

    @Resource
    private IotDeviceSessionMapper deviceSessionMapper;

    @Resource
    private SelfIotDeviceStatusMapper statusMapper;

    @Resource
    private SelfIotGatewayTopologyMapper topologyMapper;

    @Resource
    private DeviceMapper deviceMapper;

    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;

    @Resource
    private RoomMapper roomMapper;

    @Resource
    private IotDeviceProjectionService projectionService;

    @Transactional(rollbackFor = Exception.class)
    public void write(UplinkEventContext context) {
        if (context == null) return;

        DeviceResolution resolution = resolveDevice(context);
        String beforeAckJson = JsonUtils.toJsonString(context.toSafeLogMap());

        if (!Boolean.TRUE.equals(context.getTopicGatewayMacMatched())) {
            context.getWarnings().add("Topic中的gatewayMac与51帧内gatewayMac不一致，已隔离，不进入ACK和状态更新流程");
            persistEvent(context, resolution, "invalid", "TOPIC_MAC_NOT_MATCH_FRAME_MAC");
            log.warn("[LKL网关MQTT上行][MAC不一致已隔离][topic={}, topicGatewayMac={}, frameGatewayMac={}]",
                    context.getTopic(), context.getTopicGatewayMac(), context.getGatewayMac());
            return;
        }
        if (!isAuthorizedGateway(context, resolution)) {
            context.getWarnings().add("productKey + gatewayMac 未通过设备认证关系校验，已隔离");
            persistEvent(context, resolution, "invalid", "DEVICE_AUTH_NOT_MATCH");
            log.warn("[LKL网关MQTT上行][认证关系不匹配已隔离][productKey={}, gatewayMac={}]",
                    context.getProductKey(), context.getGatewayMac());
            return;
        }

        // ACK/事务收敛必须先于事件去重。QoS1、网关重发或历史脏数据都可能让事件表命中唯一键；
        // 如果先 return，会出现“设备实际成功，但 command/topology 永远卡在处理中”。
        // CommandAckMatcher 自身按命令状态做幂等，因此重复调用是安全的。
        String matchedCommandNo = commandAckMatcher.match(context, beforeAckJson);
        context.setCommandAckMatched(matchedCommandNo != null);
        context.setMatchedCommandNo(matchedCommandNo);

        SelfIotDeviceEventDO event = persistEvent(context, resolution, resolveEventType(context),
                context.getLogTypeHex() + "/" + context.getLogSubTypeHex());
        if (event == null) {
            return;
        }

        // Unlike h_self_iot_device_event, the business lock-log list is backed by MongoDB.
        // This projection is explicitly retried from MySQL if MongoDB is unavailable.
        lockLogProjectionService.projectSafely(event);
        updateRuntimeState(context, resolution);
        DeviceDO projectedDevice = resolution.device != null ? resolution.device : resolution.gatewayDevice;
        if (projectedDevice != null) {
            projectionService.reportUplink(projectedDevice.getId(), context.getPayload(), resolveReportTime(context),
                    context.getRawPayloadHex(), resolveProjectionMethod(context), context.getLogIdHex());
        }
        log.info("[LKL网关MQTT上行][解析落库完成] {}", JsonUtils.toJsonString(context.toSafeLogMap()));
    }

    /** @return 首次事件返回已插入记录；重复事件返回null。 */
    private SelfIotDeviceEventDO persistEvent(UplinkEventContext context,
                                               DeviceResolution resolution,
                                               String eventType,
                                               String eventCode) {
        SelfIotDeviceEventDO event = new SelfIotDeviceEventDO();
        event.setDeviceId(resolution.device == null ? null : resolution.device.getId());
        event.setDeviceMac(firstNonBlank(resolution.deviceMac, context.getGatewayMac()));
        event.setStoreId(resolution.storeId);
        event.setRoomId(resolution.roomId);
        event.setBindId(resolution.bindId);
        event.setGatewayMac(context.getGatewayMac());
        event.setProductKey(context.getProductKey());
        event.setTopic(context.getTopic());
        event.setTopicGatewayMac(context.getTopicGatewayMac());
        event.setTopicGatewayMacMatched(context.getTopicGatewayMacMatched());
        event.setEventType(eventType);
        event.setEventName(context.getEventName());
        event.setEventCode(eventCode);
        event.setEventCategory(context.getCategory());
        event.setLogId(context.getLogId());
        event.setLogIdHex(context.getLogIdHex());
        event.setLogType(context.getLogTypeHex());
        event.setLogSubType(context.getLogSubTypeHex());
        event.setContentHex(context.getContentHex());
        event.setRawPayloadHex(context.getRawPayloadHex());
        event.setCommandAckMatched(Boolean.TRUE.equals(context.getCommandAckMatched()));
        event.setMatchedCommandNo(context.getMatchedCommandNo());
        // 设备端 logId 是“单次 MQTT 连接生命周期内”的流水号，设备重启/重连后会从小值重新开始。
        // 旧唯一键只按 gatewayMac + logId + type + subType 去重，会把新会话的正常 5 分钟 C1/01
        // 误判成历史重复事件。这里把当前 EMQX 连接时间投影成 session epoch，作为数据库幂等作用域。
        // 同一会话内 QoS1 重投仍然命中唯一键；设备重连后则允许相同 logId 再次正常入库。
        long mqttSessionEpoch = resolveMqttSessionEpoch(context);
        context.setMqttSessionEpoch(mqttSessionEpoch);
        event.setMqttSessionEpoch(mqttSessionEpoch);
        event.setPayloadJson(JsonUtils.toJsonString(context.toPersistenceMap()));
        event.setReportTime(resolveReportTime(context));
        event.setReceiveTime(LocalDateTime.now(ZoneId.of("Asia/Shanghai")));
        // Historical rows are not replayed implicitly. New C4/01 frames are compensatable.
        event.setLockLogSyncStatus("C4".equalsIgnoreCase(context.getLogTypeHex())
                && "01".equalsIgnoreCase(context.getLogSubTypeHex()) ? 0 : 2);
        event.setDeleted(false);
        try {
            eventMapper.insert(event);
            return event;
        } catch (DuplicateKeyException ex) {
            // 关键并发场景：重复 0x51 由两个 MQTT business 线程同时处理。即使“未匹配”的
            // 副本先抢到唯一键，后续已确认 ACK 的副本也必须把已有事件提升为 matched=true，
            // 否则调试台会出现“命令已成功、事件却未配对”的假超时。该更新是单向提升，安全幂等。
            int promoted = 0;
            if (Boolean.TRUE.equals(context.getCommandAckMatched()) && context.getMatchedCommandNo() != null) {
                promoted = eventMapper.promoteCommandAckMatch(
                        context.getGatewayMac(), mqttSessionEpoch, context.getLogId(),
                        context.getLogTypeHex(), context.getLogSubTypeHex(),
                        context.getMatchedCommandNo(), JsonUtils.toJsonString(context.toPersistenceMap()),
                        context.getContentHex(), context.getRawPayloadHex());
            }
            log.warn("[LKL网关MQTT上行][同会话重复事件][ACK已幂等收敛][gatewayMac={}, sessionEpoch={}, logId={}, type={}, subType={}, matched={}, promotedRows={}]",
                    context.getGatewayMac(), mqttSessionEpoch, context.getLogIdHex(), context.getLogTypeHex(), context.getLogSubTypeHex(),
                    context.getCommandAckMatched(), promoted);
            return null;
        }
    }

    /**
     * 当前上行事件的 MQTT 会话代号。
     *
     * <p>优先使用 iot_device_session.connected_at 的 epochMillis；EMQX 每次真实设备重连都会推进 connected_at，
     * 因而可以把设备端会重置的 logId 限定在“本次连接”内做幂等。历史数据统一为 0，新版本第一次收到
     * 已建立会话的上行时会写入大于 0 的 epoch，从而不会继续与历史小流水号冲突。</p>
     *
     * <p>如果会话尚未建立或 connected_at 暂时为空，使用“服务器当前分钟起点”作为临时作用域，
     * 避免再次退化成跨天永久去重。正常情况下 client.connected 会早于设备 publish 到达。
     * 这里不使用设备 UTC，避免硬件时间异常破坏幂等作用域。</p>
     */
    private long resolveMqttSessionEpoch(UplinkEventContext context) {
        if (context == null || StrUtil.isBlank(context.getProductKey()) || StrUtil.isBlank(context.getGatewayMac())) {
            return 0L;
        }
        IotDeviceSessionDO session = deviceSessionMapper.selectByProductKeyAndDeviceMac(
                context.getProductKey(), context.getGatewayMac());
        if (session == null || session.getConnectedAt() == null) {
            long fallbackEpoch = (System.currentTimeMillis() / 60_000L) * 60_000L;
            log.warn("[LKL网关MQTT上行][会话作用域缺失][productKey={}, gatewayMac={}, logId={}]，本条按服务器分钟窗口幂等 sessionEpoch={}",
                    context.getProductKey(), context.getGatewayMac(), context.getLogIdHex(), fallbackEpoch);
            return fallbackEpoch;
        }
        return session.getConnectedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private boolean isAuthorizedGateway(UplinkEventContext context, DeviceResolution resolution) {
        if (context.getProductKey() == null || context.getGatewayMac() == null) return false;
        IotDeviceAuthDO auth = deviceAuthMapper.selectByProductKeyAndDeviceMac(context.getProductKey(), context.getGatewayMac());
        if (auth == null || auth.getAuthStatus() == null
                || (auth.getAuthStatus() != 1 && auth.getAuthStatus() != 3)) {
            return false;
        }
        return resolution.gatewayDevice == null || auth.getDeviceDbId() == null
                || Objects.equals(auth.getDeviceDbId(), resolution.gatewayDevice.getId());
    }

    private void updateRuntimeState(UplinkEventContext context, DeviceResolution resolution) {
        String json = JsonUtils.toJsonString(context.toSafeLogMap());
        LocalDateTime reportTime = resolveReportTime(context);
        int logType = context.getLogType() == null ? -1 : context.getLogType();
        int logSubType = context.getLogSubType() == null ? -1 : context.getLogSubType();

        if (logType == 0xC1 && logSubType == 0x01) {
            // C1/01 的网关在线融合、3周期超时判离线由 GatewayHeartbeatService/Watchdog 负责；
            // 这里保留设备运行快照与 BLE 子设备 bitmask 投影，避免把通用 lastSeen 当作“心跳专用时间”。
            updateDeviceAndStatus(resolution.gatewayDevice, resolution.gatewayBind, null,
                    null, "heartbeat", null, json, true, reportTime);
            updateGatewayChildrenByStateMask(context, json, reportTime);
            return;
        }

        if (logType == 0xC5 && (logSubType == 0x01 || logSubType == 0x02)) {
            boolean connected = logSubType == 0x01;
            updateTopology(context, resolution, connected ? 1 : 0, connected ? 1 : 0, null, json, reportTime);
            updateDeviceAndStatus(resolution.device, resolution.bind, resolution.topology,
                    connected ? 1 : 0, connected ? "ble_connected" : "ble_disconnected", null, json, false, reportTime);
            return;
        }

        if (logType == 0xC4 && logSubType == 0x01) {
            updateTopology(context, resolution, 1, 1, null, json, reportTime);
            updateDeviceAndStatus(resolution.device, resolution.bind, resolution.topology,
                    1, "ble_lock_log", null, json, false, reportTime);
            return;
        }

        Integer power = numberFromPayload(context.getPayload(), "powerState");
        // 除C4/C5等明确BLE在线语义外，普通事件只更新lastSeen/workStatus，不把设备强行改ONLINE。
        updateDeviceAndStatus(resolution.device, resolution.bind, resolution.topology,
                null, resolveEventType(context), power, json, false, reportTime);
    }

    private void updateGatewayChildrenByStateMask(UplinkEventContext context, String json, LocalDateTime reportTime) {
        Integer stateMask = numberFromPayload(context.getPayload(), "bleDirectStateMask");
        if (stateMask == null) {
            return;
        }
        List<SelfIotGatewayTopologyDO> children = topologyMapper.selectActiveChildrenByGatewayMac(context.getGatewayMac());
        for (SelfIotGatewayTopologyDO child : children) {
            if (child == null || child.getDirectIndex() == null) {
                continue;
            }
            int bit = child.getDirectIndex();
            if (bit < 0 || bit > 7) {
                continue;
            }
            int online = (stateMask & (1 << bit)) != 0 ? 1 : 0;
            topologyMapper.updateRuntimeStatus(child.getId(), online, online, null, null,
                    context.getLogTypeHex() + "/" + context.getLogSubTypeHex(), context.getEventName(), json, reportTime);
            DeviceDO childDevice = deviceMapper.selectById(child.getChildDeviceId());
            RoomDeviceBindDO childBind = roomDeviceBindMapper.selectActiveByDeviceId(child.getChildDeviceId());
            updateDeviceAndStatus(childDevice, childBind, child, online,
                    online == 1 ? "ble_connected" : "ble_disconnected", null, json, false, reportTime);
        }
    }

    private void updateTopology(UplinkEventContext context,
                                DeviceResolution resolution,
                                Integer onlineStatus,
                                Integer directConnectStatus,
                                Integer signalStrength,
                                String json,
                                LocalDateTime reportTime) {
        if (resolution.topology == null) {
            return;
        }
        String broadcastHex = textFromPayload(context.getPayload(), "broadcastHex");
        topologyMapper.updateRuntimeStatus(resolution.topology.getId(), onlineStatus, directConnectStatus,
                signalStrength, broadcastHex, context.getLogTypeHex() + "/" + context.getLogSubTypeHex(),
                context.getEventName(), json, reportTime);
    }

    private void updateDeviceAndStatus(DeviceDO device,
                                       RoomDeviceBindDO bind,
                                       SelfIotGatewayTopologyDO topology,
                                       Integer onlineStatus,
                                       String workStatus,
                                       Integer power,
                                       String json,
                                       boolean property,
                                       LocalDateTime reportTime) {
        if (device == null) return;
        LocalDateTime effectiveReportTime = reportTime == null ? LocalDateTime.now() : reportTime;
        SelfIotDeviceStatusDO status = statusMapper.selectByDeviceId(device.getId());
        boolean applied;
        if (status == null) {
            status = buildNewStatus(device, bind, topology, onlineStatus, workStatus, power, json, property, effectiveReportTime);
            try {
                statusMapper.insert(status);
                applied = true;
            } catch (DuplicateKeyException ex) {
                status = statusMapper.selectByDeviceId(device.getId());
                applied = status != null && updateExistingStatus(status, device, bind, topology, onlineStatus,
                        workStatus, power, json, property, effectiveReportTime) > 0;
            }
        } else {
            applied = updateExistingStatus(status, device, bind, topology, onlineStatus,
                    workStatus, power, json, property, effectiveReportTime) > 0;
        }
        if (!applied) {
            log.debug("[LKL网关MQTT上行][旧事件不覆盖新状态][deviceId={}, reportTime={}]", device.getId(), effectiveReportTime);
            return;
        }

        // h_device 没有事件版本字段，因此只有 status CAS 成功后才同步展示字段。
        if (onlineStatus != null) device.setOnlineStatus(onlineStatus);
        if (power != null) device.setPower(power);
        device.setUpdater("mqtt");
        device.setUpdateTime(LocalDateTime.now());
        deviceMapper.updateById(device);

        if (power != null && bind != null && bind.getStoreId() != null) {
            try {
                roomMapper.updateRoomPowerByStoreIdAndDeviceId(bind.getStoreId(), String.valueOf(power), device.getDeviceMac());
            } catch (Exception ex) {
                log.warn("[LKL网关MQTT上行][同步房间电量失败][storeId={}, mac={}, power={}]",
                        bind.getStoreId(), device.getDeviceMac(), power, ex);
            }
        }
    }

    private SelfIotDeviceStatusDO buildNewStatus(DeviceDO device, RoomDeviceBindDO bind,
                                                  SelfIotGatewayTopologyDO topology, Integer onlineStatus,
                                                  String workStatus, Integer power, String json, boolean property,
                                                  LocalDateTime reportTime) {
        SelfIotDeviceStatusDO status = new SelfIotDeviceStatusDO();
        status.setDeviceId(device.getId());
        status.setDeviceMac(device.getDeviceMac());
        status.setDeleted(false);
        fillStatusRelation(status, bind, topology);
        if (onlineStatus != null) status.setOnlineStatus(onlineStatus);
        if (workStatus != null) status.setWorkStatus(workStatus);
        if (power != null) status.setPower(power);
        status.setFirmwareVersion(device.getFirmwareVersion());
        status.setHardwareVersion(device.getHardwareVersion());
        status.setProtocolVersion(device.getProtocolVersion());
        if (property) status.setLastPropertyJson(json); else status.setLastEventJson(json);
        status.setLastReportTime(reportTime);
        status.setLastSeenTime(LocalDateTime.now());
        return status;
    }

    private int updateExistingStatus(SelfIotDeviceStatusDO status, DeviceDO device, RoomDeviceBindDO bind,
                                     SelfIotGatewayTopologyDO topology, Integer onlineStatus, String workStatus,
                                     Integer power, String json, boolean property, LocalDateTime reportTime) {
        LambdaUpdateWrapper<SelfIotDeviceStatusDO> wrapper = new LambdaUpdateWrapper<SelfIotDeviceStatusDO>()
                .set(onlineStatus != null, SelfIotDeviceStatusDO::getOnlineStatus, onlineStatus)
                .set(workStatus != null, SelfIotDeviceStatusDO::getWorkStatus, workStatus)
                .set(power != null, SelfIotDeviceStatusDO::getPower, power)
                .set(StrUtil.isNotBlank(device.getFirmwareVersion()), SelfIotDeviceStatusDO::getFirmwareVersion, device.getFirmwareVersion())
                .set(StrUtil.isNotBlank(device.getHardwareVersion()), SelfIotDeviceStatusDO::getHardwareVersion, device.getHardwareVersion())
                .set(StrUtil.isNotBlank(device.getProtocolVersion()), SelfIotDeviceStatusDO::getProtocolVersion, device.getProtocolVersion())
                .set(property, SelfIotDeviceStatusDO::getLastPropertyJson, json)
                .set(!property, SelfIotDeviceStatusDO::getLastEventJson, json)
                .set(SelfIotDeviceStatusDO::getLastReportTime, reportTime)
                .set(SelfIotDeviceStatusDO::getLastSeenTime, LocalDateTime.now())
                .eq(SelfIotDeviceStatusDO::getId, status.getId())
                .eq(SelfIotDeviceStatusDO::getDeleted, false)
                .and(w -> w.isNull(SelfIotDeviceStatusDO::getLastReportTime)
                        .or().le(SelfIotDeviceStatusDO::getLastReportTime, reportTime));
        if (bind != null) {
            wrapper.set(SelfIotDeviceStatusDO::getStoreId, bind.getStoreId())
                    .set(SelfIotDeviceStatusDO::getRoomId, bind.getRoomId())
                    .set(SelfIotDeviceStatusDO::getBindId, bind.getId())
                    .set(SelfIotDeviceStatusDO::getGatewayDeviceId, bind.getGatewayDeviceId())
                    .set(SelfIotDeviceStatusDO::getGatewayMac, bind.getGatewayMac());
        } else if (topology != null) {
            wrapper.set(SelfIotDeviceStatusDO::getStoreId, topology.getStoreId())
                    .set(SelfIotDeviceStatusDO::getRoomId, topology.getRoomId())
                    .set(SelfIotDeviceStatusDO::getBindId, topology.getChildBindId())
                    .set(SelfIotDeviceStatusDO::getGatewayDeviceId, topology.getGatewayDeviceId())
                    .set(SelfIotDeviceStatusDO::getGatewayMac, topology.getGatewayMac());
        }
        return statusMapper.update(null, wrapper);
    }

    private void fillStatusRelation(SelfIotDeviceStatusDO status, RoomDeviceBindDO bind, SelfIotGatewayTopologyDO topology) {
        if (bind != null) {
            status.setStoreId(bind.getStoreId());
            status.setRoomId(bind.getRoomId());
            status.setBindId(bind.getId());
            status.setGatewayDeviceId(bind.getGatewayDeviceId());
            status.setGatewayMac(bind.getGatewayMac());
        } else if (topology != null) {
            status.setStoreId(topology.getStoreId());
            status.setRoomId(topology.getRoomId());
            status.setBindId(topology.getChildBindId());
            status.setGatewayDeviceId(topology.getGatewayDeviceId());
            status.setGatewayMac(topology.getGatewayMac());
        }
    }

    private DeviceResolution resolveDevice(UplinkEventContext context) {
        DeviceResolution result = new DeviceResolution();
        result.gatewayDevice = deviceMapper.selectByDeviceMac(context.getGatewayMac());
        result.gatewayBind = roomDeviceBindMapper.selectActiveByDeviceMac(context.getGatewayMac());

        String childMac = resolveChildMac(context);
        if (childMac != null && !Objects.equals(childMac, context.getGatewayMac())) {
            result.topology = topologyMapper.selectActiveByGatewayChildMac(context.getGatewayMac(), childMac);
            if (result.topology != null) {
                result.device = deviceMapper.selectById(result.topology.getChildDeviceId());
                result.bind = roomDeviceBindMapper.selectActiveByDeviceId(result.topology.getChildDeviceId());
                result.deviceMac = result.topology.getChildMac();
                result.storeId = result.topology.getStoreId();
                result.roomId = result.topology.getRoomId();
                result.bindId = result.topology.getChildBindId();
                return result;
            }
            result.device = deviceMapper.selectByDeviceMac(childMac);
            result.bind = roomDeviceBindMapper.selectActiveByDeviceMac(childMac);
            result.deviceMac = childMac;
            fillRoom(result, result.bind);
            return result;
        }

        result.device = result.gatewayDevice;
        result.bind = result.gatewayBind;
        result.deviceMac = context.getGatewayMac();
        fillRoom(result, result.gatewayBind);
        return result;
    }

    private void fillRoom(DeviceResolution result, RoomDeviceBindDO bind) {
        if (bind == null) {
            return;
        }
        result.storeId = bind.getStoreId();
        result.roomId = bind.getRoomId();
        result.bindId = bind.getId();
    }

    private String resolveChildMac(UplinkEventContext context) {
        Map<String, Object> payload = context.getPayload();
        if (payload == null || payload.isEmpty()) {
            return null;
        }
        return normalizeMac(firstNonBlank(
                textFromPayload(payload, "childMac"),
                textFromPayload(payload, "lockMac"),
                textFromPayload(payload, "targetMac"),
                textFromPayload(payload, "deviceMac")));
    }

    private String resolveProjectionMethod(UplinkEventContext context) {
        if (context.getLogType() != null && context.getLogType() == 0xC1) return "thing.property.post";
        if (context.getLogType() != null && context.getLogType() == 0xC5) return "thing.state.update";
        return "thing.event.post";
    }

    private String resolveEventType(UplinkEventContext context) {
        if (context.getLogType() == null) return "event";
        switch (context.getLogType()) {
            case 0xC1: return "heartbeat";
            case 0xC2: return "ack";
            case 0xC3: return "config";
            case 0xC4: return "ble_lock";
            case 0xC5: return "ble_status";
            case 0xCF: return "batch";
            default: return "event";
        }
    }

    private LocalDateTime resolveReportTime(UplinkEventContext context) {
        LocalDateTime receiveTime = context.getReportTime() == null
                ? LocalDateTime.now(ZoneId.of("Asia/Shanghai")) : context.getReportTime();
        if (context.getUtcSeconds() == null) {
            return receiveTime;
        }
        try {
            LocalDateTime deviceTime = LocalDateTime.ofInstant(
                    Instant.ofEpochSecond(context.getUtcSeconds()), ZoneId.of("Asia/Shanghai"));
            long driftSeconds = Math.abs(Duration.between(receiveTime, deviceTime).getSeconds());
            if (driftSeconds > 300) {
                String warning = "设备UTC与服务端接收时间偏差超过5分钟，状态排序改用服务端时间，driftSeconds=" + driftSeconds;
                if (!context.getWarnings().contains(warning)) context.getWarnings().add(warning);
                return receiveTime;
            }
            return deviceTime;
        } catch (Exception ex) {
            String warning = "设备UTC解析失败，状态排序改用服务端时间";
            if (!context.getWarnings().contains(warning)) context.getWarnings().add(warning);
            return receiveTime;
        }
    }

    private Integer numberFromPayload(Map<String, Object> payload, String key) {
        if (payload == null || key == null) return null;
        Object value = payload.get(key);
        if (value instanceof Number) return ((Number) value).intValue();
        if (value == null) return null;
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (Exception ignored) {
            return null;
        }
    }

    private String textFromPayload(Map<String, Object> payload, String key) {
        if (payload == null || key == null) return null;
        Object value = payload.get(key);
        if (value == null) return null;
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    private String firstNonBlank(String... values) {
        if (values == null) return null;
        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) {
                return value.trim();
            }
        }
        return null;
    }

    private String normalizeMac(String mac) {
        if (mac == null) return null;
        String value = mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
        return value.isEmpty() ? null : value;
    }

    private static class DeviceResolution {
        private DeviceDO gatewayDevice;
        private RoomDeviceBindDO gatewayBind;
        private DeviceDO device;
        private RoomDeviceBindDO bind;
        private SelfIotGatewayTopologyDO topology;
        private String deviceMac;
        private Long storeId;
        private Long roomId;
        private Long bindId;
    }
}
