package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.util.IdUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.service.log.LockBroadcastSnapshotService;
import java.time.Instant;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceAuthDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.service.alert.AlertEventService;
import com.nexloko.lkl.module.hotel.service.log.UnifiedLockLogService;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceEventDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceAuthMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceEventMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotGatewayTopologyMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Objects;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;

/** Durable MySQL event -> Mongo lock_log projection. Each attempt is idempotent on uplink_event_id. */
@Slf4j
@Component
public class SelfGatewayLockLogProjectionService {
    private static final ZoneId CHINA = ZoneId.of("Asia/Shanghai");
    private static final String COLLECTION = "lock_log";
    /** MySQL h_self_iot_device_event.lock_log_sync_status, no DDL changes required. */
    static final int STATUS_PENDING = 0;
    static final int STATUS_DONE = 1;
    static final int STATUS_IGNORED = 2;
    static final int STATUS_REJECTED = 3;
    static final int STATUS_RETRY_FAILURE = -1;
    static final int STATUS_WAITING_ASSOCIATION = -2;

    /** Missing topology/master data is not a Mongo outage; retry it less aggressively. */
    @Value("${lkl.self-iot.lock-log.association-retry-seconds:300}")
    private long associationRetrySeconds;
    @Value("${lkl.self-iot.lock-log.failure-retry-seconds:120}")
    private long failureRetrySeconds;

    @Resource private SelfIotDeviceEventMapper eventMapper;
    @Resource private SelfIotGatewayTopologyMapper topologyMapper;
    @Resource private IotDeviceAuthMapper authMapper;
    @Resource private RoomMapper roomMapper;
    @Resource private StoreMapper storeMapper;
    @Resource private MongoTemplate mongoTemplate;
    @Resource private AlertEventService alertEventService;
    @Resource private SelfGatewayExchangeAuditService exchangeAuditService;
    @Resource private UnifiedLockLogService unifiedLockLogService;

    /** Missing binding/master data must NOT be reported as a MongoDB write failure. */
    private static final class AssociationPendingException extends RuntimeException {
        AssociationPendingException(String message) { super(message); }
    }

    static boolean isBroadcastType(String type, String subtype) {
        return "C3".equalsIgnoreCase(type) && ("03".equalsIgnoreCase(subtype) || "05".equalsIgnoreCase(subtype));
    }

    /** Called after MySQL commit; never fails an MQTT/remote-unlock ACK on a projection error. */
    public void projectSafely(SelfIotDeviceEventDO event) {
        if (event == null || event.getId() == null) return;
        boolean broadcast = isBroadcastType(event.getLogType(), event.getLogSubType());
        if (!broadcast && !("C4".equalsIgnoreCase(event.getLogType())
                && "01".equalsIgnoreCase(event.getLogSubType()))) return;
        try {
            int result = project(event);
            mark(event.getId(), result, null);
            if (result == STATUS_DONE && !broadcast) {
                alertSafely(event);
            } else {
                markAlert(event.getId(), STATUS_IGNORED, null); // Not a B1 physical event.
            }
        } catch (AssociationPendingException ex) {
            // Durable state + delayed recheck. Never invent a binding from the BLE payload.
            mark(event.getId(), STATUS_WAITING_ASSOCIATION, ex.getMessage());
            if (!Objects.equals(event.getLockLogSyncStatus(), STATUS_WAITING_ASSOCIATION)) {
                log.warn("[门锁日志][待关联，延迟补偿][eventId={}, gatewayMac={}, lockMac={}, reason={}]",
                        event.getId(), event.getGatewayMac(), event.getDeviceMac(), ex.getMessage());
            } else {
                log.debug("[门锁日志][关联仍未恢复][eventId={}, gatewayMac={}, lockMac={}, reason={}]",
                        event.getId(), event.getGatewayMac(), event.getDeviceMac(), ex.getMessage());
            }
        } catch (RuntimeException ex) {
            String error = ex.getClass().getSimpleName() + ":" + ex.getMessage();
            mark(event.getId(), STATUS_RETRY_FAILURE, truncate(error));
            log.error("[门锁日志][投影技术失败，等待补偿][eventId={}, gatewayMac={}, lockMac={}]",
                    event.getId(), event.getGatewayMac(), event.getDeviceMac(), ex);
        }
    }

    private static String truncate(String value) {
        return value == null ? "unknown" : value.substring(0, Math.min(240, value.length()));
    }

    /** 1 projected, 2 unsupported frame, 3 rejected malformed/untrusted report. */
    private int project(SelfIotDeviceEventDO event) {
        boolean broadcast = isBroadcastType(event.getLogType(), event.getLogSubType());
        GatewayBleLockLogDecoder.Parsed decoded = null;
        JsonNode envelope = null;
        String lockMac;
        if (broadcast) {
            if (!Boolean.TRUE.equals(event.getTopicGatewayMacMatched()) || "invalid".equals(event.getEventType())) {
                return STATUS_REJECTED;
            }
            envelope = JsonUtils.parseTree(event.getPayloadJson());
            if (envelope == null) return STATUS_REJECTED;
            JsonNode scan = envelope.path("decoded");
            lockMac = scan.path("childMac").asText(scan.path("deviceMac").asText());
            if (!scan.path("found").asBoolean() || !scan.path("configMarkerMatched").asBoolean(true)
                    || !lockMac.equalsIgnoreCase(event.getDeviceMac())
                    || !LockBroadcastSnapshotService.isVerifiedBroadcast(scan.path("broadcastHex").asText(), lockMac)) {
                return STATUS_REJECTED;
            }
        } else {
            try {
                decoded = GatewayBleLockLogDecoder.decode(event.getContentHex());
            } catch (com.nexloko.lkl.framework.common.exception.ServiceException | IllegalArgumentException ex) {
                log.warn("[门锁日志][协议非法，已隔离][eventId={}, reason={}]",event.getId(),ex.getMessage());
                return STATUS_REJECTED;
            }
            if (decoded == null) return STATUS_IGNORED;
            lockMac = decoded.lockMac;
        }
        // Strictly refuse to attach a lock to an arbitrary gateway, even if its MAC exists in inventory.
        SelfIotGatewayTopologyDO topology = topologyMapper.selectActiveByGatewayChildMac(event.getGatewayMac(), lockMac);
        if (topology == null || topology.getChildDeviceId() == null) {
            throw new AssociationPendingException("TOPOLOGY_MISSING:当前网关/门锁无有效拓扑或缺少子设备ID");
        }
        if (event.getStoreId() != null && topology.getStoreId() != null
                && !event.getStoreId().equals(topology.getStoreId())) return 3;
        if (event.getRoomId() != null && topology.getRoomId() != null
                && !event.getRoomId().equals(topology.getRoomId())) return 3;
        if (event.getDeviceId() != null && !event.getDeviceId().equals(topology.getChildDeviceId())) {
            log.warn("[门锁日志][事件与拓扑设备ID不一致][eventId={}]", event.getId());
            return 3;
        }
        IotDeviceAuthDO auth = authMapper.selectByProductKeyAndDeviceMac(event.getProductKey(), event.getGatewayMac());
        if (auth == null || !(Integer.valueOf(1).equals(auth.getAuthStatus())
                || Integer.valueOf(3).equals(auth.getAuthStatus()))) {
            log.warn("[门锁日志][网关授权不合法][eventId={}]", event.getId());
            return 3;
        }
        if (auth.getDeviceDbId() != null && topology.getGatewayDeviceId() != null
                && !auth.getDeviceDbId().equals(topology.getGatewayDeviceId())) {
            log.warn("[门锁日志][网关认证设备ID与拓扑不一致][eventId={}]", event.getId());
            return 3;
        }
        // Event was resolved at receipt time; topology can change after the event arrives.
        Long storeId = event.getStoreId() != null ? event.getStoreId() : topology.getStoreId();
        Long roomId = event.getRoomId() != null ? event.getRoomId() : topology.getRoomId();
        RoomDO room = roomId == null ? null : roomMapper.selectById(roomId);
        if (room != null && Boolean.TRUE.equals(room.getDeleted())) return 3;
        if (room != null && storeId != null && !storeId.equals(room.getStoreId())) return 3;
        if (room != null && storeId == null) storeId = room.getStoreId();
        if (storeId == null || room == null) {
            // Unallocated devices have no room log to attach to; retain the upstream event for later replay.
            throw new AssociationPendingException("ROOM_MISSING:门锁尚未关联有效门店和房间");
        }
        StoreDO store = storeMapper.selectByIdAndDeletedFalse(storeId);
        if (store == null) {
            throw new AssociationPendingException("STORE_MISSING:门锁所属门店不存在或已删除");
        }
        // 部分旧网关认证行 iot_device_auth.tenant_id 为空：不能据此永久丢弃已校验拓扑的 C4/01。
        // 优先认证表中的租户；缺失时，仅从经 topology + room 一致性验证的门店补齐。
        // 双方都有且不相同则拒绝跨租户关联；双方都缺失时留在补偿队列，禁止使用默认租户。
        Long tenantId = resolveProjectionTenantId(auth.getTenantId(), store.getTenantId());
        if (tenantId == null) {
            throw new AssociationPendingException("TENANT_MISSING:网关认证和所属门店均缺少租户ID");
        }
        if (auth.getTenantId() != null && store.getTenantId() != null
                && !auth.getTenantId().equals(store.getTenantId().longValue())) {
            log.warn("[门锁日志][网关认证和门店租户冲突][eventId={}, storeId={}]", event.getId(), storeId);
            return 3;
        }
        final Date received = date(event.getReceiveTime() == null ? LocalDateTime.now(CHINA) : event.getReceiveTime());
        if (broadcast) {
            JsonNode scan = envelope.path("decoded");
            String receivedAt = envelope.path("mqttReceivedAt").asText(null);
            Instant observed = receivedAt == null ? received.toInstant() : Instant.parse(receivedAt);
            unifiedLockLogService.recordGatewayBroadcast(tenantId, storeId, roomId, topology.getChildDeviceId(),
                    room.getNum(), lockMac, event.getId(), scan.path("broadcastHex").asText(),
                    scan.path("signalStrength").isNumber() ? scan.get("signalStrength").asInt() : null, observed);
            return STATUS_DONE;
        }
        if (("B0".equals(decoded.cmd) || "B2".equals(decoded.cmd))
                && exchangeAuditService.recordReply(event, tenantId, storeId, topology.getChildDeviceId(),
                        room.getNum(), decoded.lockMac, decoded.rawBleHex)) {
            return STATUS_DONE;
        }
        if (!"B1".equals(decoded.cmd)) {
            unifiedLockLogService.recordGatewayEvent(tenantId, storeId, topology.getChildDeviceId(),
                    room.getNum(), decoded.lockMac, "UNKNOWN", "mqtt-event-" + event.getId(),
                    decoded.rawBleHex, received.toInstant());
            return STATUS_DONE;
        }
        final Date occurred = decoded.eventTime == null ? null : date(decoded.eventTime);
        Query query = Query.query(Criteria.where("gateway_uplink_event_id").is(event.getId()));
        Update u = new Update();
        u.setOnInsert("id", IdUtil.getSnowflakeNextId()); // avoid collision with legacy lock_log business IDs
        u.setOnInsert("gateway_uplink_event_id", event.getId());
        u.setOnInsert("tenant_id", tenantId);
        u.setOnInsert("store_id", storeId);
        u.setOnInsert("deviceId", topology.getChildDeviceId());
        u.setOnInsert("deviceMac", decoded.lockMac);
        u.setOnInsert("gateway_mac", event.getGatewayMac());
        u.setOnInsert("room", room.getNum());
        u.setOnInsert("type", 2);
        u.setOnInsert("cmd", decoded.cmd);
        u.setOnInsert("sendCmd", null);
        u.setOnInsert("messageId", String.valueOf(decoded.sequence));
        u.setOnInsert("recordMessageId", String.valueOf(decoded.sequence));
        u.setOnInsert("log_scene", "SELF_GATEWAY");
        u.setOnInsert("data_channel", "SELF_GATEWAY_UPLOAD");
        u.setOnInsert("platform_source", "NEXLOKO_SELF_GATEWAY");
        u.setOnInsert("source", "NexLoko自有网关 C4/01 BLE上传");
        u.setOnInsert("contentStr", decoded.rawBleHex);
        u.setOnInsert("content", decoded.rawBleHex);
        u.setOnInsert("executeResult", decoded.resultHex());
        u.setOnInsert("description", buildDescription(decoded, event.getGatewayMac()));
        u.setOnInsert("sendTime", received);
        u.setOnInsert("lock_event_time", occurred);
        u.setOnInsert("power", decoded.battery >= 0 ? String.valueOf(decoded.battery) : null);
        u.setOnInsert("version", decoded.version >= 0 ? String.format("%02X",decoded.version) : null);
        u.setOnInsert("building", decoded.building >= 0 ? String.valueOf(decoded.building) : null);
        u.setOnInsert("floor", decoded.floor >= 0 ? String.valueOf(decoded.floor) : null);
        u.setOnInsert("functionMode", decoded.operationMode >= 0 ? String.format("%02X",decoded.operationMode) : null);
        u.setOnInsert("mqtt_log_id",event.getLogId());
        u.setOnInsert("mqtt_session_epoch",event.getMqttSessionEpoch());
        u.setOnInsert("create_time",received);
        u.setOnInsert("update_time",received);
        u.setOnInsert("creator","system-self-gateway");
        u.setOnInsert("updater","system-self-gateway");
        u.setOnInsert("deleted",false);
        try {
            mongoTemplate.upsert(query, u, COLLECTION);
        } catch (DuplicateKeyException ex) {
            // Another consumer may have won the insert. Only accept a same-source document.
            if (!mongoTemplate.exists(query, COLLECTION)) throw ex;
        }
        log.info("[门锁日志][Mongo投影完成][eventId={}, cmd={}, childMac={}, roomId={}, result={}]",
                event.getId(), decoded.cmd, decoded.lockMac, roomId, decoded.resultHex());
        return 1;
    }

    /** Alarm delivery is a separate replayable step, executed ONLY after Mongo write succeeds.
     * B0 is a command ACK, never a physical operation / fly-room input.
     */
    private void alertSafely(SelfIotDeviceEventDO event) {
        GatewayBleLockLogDecoder.Parsed decoded = GatewayBleLockLogDecoder.decode(event.getContentHex());
        if (decoded == null || !"B1".equals(decoded.cmd)) {
            markAlert(event.getId(), 2, null);
            return;
        }
        if (Integer.valueOf(1).equals(event.getLockLogAlertStatus())) return;
        try {
            Query q = Query.query(Criteria.where("gateway_uplink_event_id").is(event.getId()));
            org.bson.Document doc = mongoTemplate.findOne(q, org.bson.Document.class, COLLECTION);
            if (doc == null || !(doc.get("id") instanceof Number)) {
                throw exception(HOTEL_SELF_GATEWAY_LOCK_LOG_PROJECTION_227);
            }
            LogDO logDO = new LogDO();
            logDO.setId(((Number) doc.get("id")).longValue());
            logDO.setMongoId(String.valueOf(doc.get("_id")));
            logDO.setTenantId(((Number) doc.get("tenant_id")).longValue());
            logDO.setStoreId(((Number) doc.get("store_id")).longValue());
            logDO.setDeviceId(((Number) doc.get("deviceId")).longValue());
            logDO.setDeviceMac(decoded.lockMac);
            logDO.setRoom(String.valueOf(doc.get("room")));
            logDO.setCmd("B1");
            logDO.setType(2);
            logDO.setPlatformSource("NEXLOKO_SELF_GATEWAY");
            logDO.setLogScene("SELF_GATEWAY");
            logDO.setMessageId(String.valueOf(decoded.sequence));
            logDO.setContent(decoded.rawBleHex);
            logDO.setContentStr(decoded.rawBleHex);
            logDO.setDescription(buildDescription(decoded, event.getGatewayMac()));
            logDO.setExecuteResult(decoded.resultHex());
            logDO.setLockEventTime(decoded.eventTime);
            logDO.setSendTime(event.getReceiveTime());
            logDO.setCreateTime(event.getReceiveTime());
            alertEventService.detectByLockLogStrict(logDO);
            markAlert(event.getId(), 1, null);
            log.info("[门锁日志][飞房检测完成][eventId={}, mongoLogId={}]", event.getId(), logDO.getId());
        } catch (RuntimeException ex) {
            String err = ex.getClass().getSimpleName() + ":" + ex.getMessage();
            markAlert(event.getId(), -1, err.substring(0, Math.min(err.length(), 240)));
            log.error("[门锁日志][飞房检测失败，留待重试][eventId={}]", event.getId(), ex);
        }
    }

    private void markAlert(Long id, int status, String error) {
        eventMapper.update(null, new LambdaUpdateWrapper<SelfIotDeviceEventDO>()
                .eq(SelfIotDeviceEventDO::getId, id)
                .set(SelfIotDeviceEventDO::getLockLogAlertStatus, status)
                .set(SelfIotDeviceEventDO::getLockLogAlertError, error == null ? "" : error)
                .set(SelfIotDeviceEventDO::getLockLogAlertTime, LocalDateTime.now(CHINA)));
    }

    private static String buildDescription(GatewayBleLockLogDecoder.Parsed p, String gateway) {
        if ("B0".equals(p.cmd)) return "自有网关门锁执行回执：下发指令=" + String.format("%02X",p.instruction)
                + "，执行结果=" + p.resultHex() + "，网关=" + gateway;
        return "自有网关门锁物理操作记录：物理动作=" + String.format("%02X",p.physicalMode)
                + "，操作模式=" + String.format("%02X",p.operationMode) + "，执行结果=" + p.resultHex()
                + "，网关=" + gateway;
    }
    /** 纯计算：必须有可信的授权网关和校验通过的门店映射才能调用本方法。 */
    static Long resolveProjectionTenantId(Long authTenantId, Integer storeTenantId) {
        if (authTenantId != null) return authTenantId;
        return storeTenantId == null ? null : storeTenantId.longValue();
    }

    private static Date date(LocalDateTime time) { return Date.from(time.atZone(CHINA).toInstant()); }
    private void mark(Long id, int status, String error) {
        eventMapper.update(null,new LambdaUpdateWrapper<SelfIotDeviceEventDO>()
                .eq(SelfIotDeviceEventDO::getId,id)
                .set(SelfIotDeviceEventDO::getLockLogSyncStatus,status)
                .set(SelfIotDeviceEventDO::getLockLogSyncError,error == null ? "" : error)
                .set(SelfIotDeviceEventDO::getLockLogSyncTime,LocalDateTime.now(CHINA)));
    }

    /**
     * Three independent, bounded retry lanes prevent invalid old topology rows from starving
     * newly received lock events. State -2 is recoverable after a corrected binding appears.
     * The underlying MySQL event is always retained for manual investigation/replay.
     */
    @Scheduled(fixedDelayString = "${lkl.self-iot.lock-log.retry-delay-ms:60000}")
    public void replayPending() {
        LocalDateTime now = LocalDateTime.now(CHINA);
        LocalDateTime failedBefore = now.minusSeconds(Math.max(1, failureRetrySeconds));
        LocalDateTime associationBefore = now.minusSeconds(Math.max(1, associationRetrySeconds));

        // Lane A: fresh events and technical failures (with a time-based backoff).
        List<SelfIotDeviceEventDO> fresh = eventMapper.selectList(basePendingQuery()
                .and(w -> w.eq(SelfIotDeviceEventDO::getLockLogSyncStatus, STATUS_PENDING)
                        .or(x -> x.eq(SelfIotDeviceEventDO::getLockLogSyncStatus, STATUS_RETRY_FAILURE)
                                .and(t -> t.isNull(SelfIotDeviceEventDO::getLockLogSyncTime)
                                        .or().le(SelfIotDeviceEventDO::getLockLogSyncTime, failedBefore))))
                .orderByAsc(SelfIotDeviceEventDO::getId).last("LIMIT 100"));
        replay(fresh);

        // Lane B: missing topology/room/store/tenant. A normal absence is NOT a Mongo failure.
        List<SelfIotDeviceEventDO> awaiting = eventMapper.selectList(basePendingQuery()
                .eq(SelfIotDeviceEventDO::getLockLogSyncStatus, STATUS_WAITING_ASSOCIATION)
                .and(w -> w.isNull(SelfIotDeviceEventDO::getLockLogSyncTime)
                        .or().le(SelfIotDeviceEventDO::getLockLogSyncTime, associationBefore))
                .orderByAsc(SelfIotDeviceEventDO::getLockLogSyncTime)
                .orderByAsc(SelfIotDeviceEventDO::getId).last("LIMIT 30"));
        replay(awaiting);

        // Lane C: Mongo projection already succeeded; fly-room alert detection alone needs replay.
        List<SelfIotDeviceEventDO> alertPending = eventMapper.selectList(basePendingQuery()
                .eq(SelfIotDeviceEventDO::getLogType, "C4")
                .eq(SelfIotDeviceEventDO::getLockLogSyncStatus, STATUS_DONE)
                .and(w -> w.isNull(SelfIotDeviceEventDO::getLockLogAlertStatus)
                        .or().eq(SelfIotDeviceEventDO::getLockLogAlertStatus, STATUS_PENDING)
                        .or(x -> x.eq(SelfIotDeviceEventDO::getLockLogAlertStatus, STATUS_RETRY_FAILURE)
                                .and(t -> t.isNull(SelfIotDeviceEventDO::getLockLogAlertTime)
                                        .or().le(SelfIotDeviceEventDO::getLockLogAlertTime, failedBefore))))
                .orderByAsc(SelfIotDeviceEventDO::getId).last("LIMIT 30"));
        replay(alertPending);
    }

    private LambdaQueryWrapper<SelfIotDeviceEventDO> basePendingQuery() {
        return new LambdaQueryWrapper<SelfIotDeviceEventDO>()
                .and(kind -> kind.eq(SelfIotDeviceEventDO::getLogType, "C4")
                        .eq(SelfIotDeviceEventDO::getLogSubType, "01")
                        .or(gateway -> gateway.eq(SelfIotDeviceEventDO::getLogType, "C3")
                                .in(SelfIotDeviceEventDO::getLogSubType, "03", "05")))
                .eq(SelfIotDeviceEventDO::getDeleted, false);
    }

    private void replay(List<SelfIotDeviceEventDO> events) {
        if (events == null) return;
        for (SelfIotDeviceEventDO event : events) projectSafely(event);
    }
}
