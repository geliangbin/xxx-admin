package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import cn.hutool.core.util.IdUtil;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceAuthDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.service.alert.AlertEventService;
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

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;

/** Durable MySQL event -> Mongo lock_log projection. Each attempt is idempotent on uplink_event_id. */
@Slf4j
@Component
public class SelfGatewayLockLogProjectionService {
    private static final ZoneId CHINA = ZoneId.of("Asia/Shanghai");
    private static final String COLLECTION = "lock_log";
    @Resource private SelfIotDeviceEventMapper eventMapper;
    @Resource private SelfIotGatewayTopologyMapper topologyMapper;
    @Resource private IotDeviceAuthMapper authMapper;
    @Resource private RoomMapper roomMapper;
    @Resource private StoreMapper storeMapper;
    @Resource private MongoTemplate mongoTemplate;
    @Resource private AlertEventService alertEventService;

    /** Called after MySQL event has been inserted; failures are marked for asynchronous replay. */
    public void projectSafely(SelfIotDeviceEventDO event) {
        if (event == null || event.getId() == null || !"C4".equalsIgnoreCase(event.getLogType())
                || !"01".equalsIgnoreCase(event.getLogSubType())) return;
        try {
            int result = project(event);
            mark(event.getId(), result, null);
            if (result == 1) {
                alertSafely(event);
            } else {
                markAlert(event.getId(), 2, null); // Non-B1 / invalid protocol: no alert work.
            }
        } catch (RuntimeException ex) {
            String error = ex.getClass().getSimpleName() + ":" + ex.getMessage();
            mark(event.getId(), -1, error == null ? "unknown" : error.substring(0, Math.min(240,error.length())));
            log.error("[自有门锁日志][Mongo投影失败，进入补偿队列][eventId={}, gatewayMac={}, lockMac={}]",
                    event.getId(), event.getGatewayMac(), event.getDeviceMac(), ex);
        }
    }

    /** 1 projected, 2 not a B0/B1 log, 3 rejected malformed/untrusted report. */
    private int project(SelfIotDeviceEventDO event) {
        GatewayBleLockLogDecoder.Parsed decoded;
        try {
            decoded = GatewayBleLockLogDecoder.decode(event.getContentHex());
        } catch (IllegalArgumentException ex) {
            log.warn("[自有门锁日志][协议非法，已隔离][eventId={}, reason={}]",event.getId(),ex.getMessage());
            return 3;
        }
        if (decoded == null) return 2;
        // Strictly refuse to attach a lock to an arbitrary gateway, even if its MAC exists in inventory.
        SelfIotGatewayTopologyDO topology = topologyMapper.selectActiveByGatewayChildMac(event.getGatewayMac(), decoded.lockMac);
        if (topology == null || topology.getChildDeviceId() == null) {
            log.warn("[自有门锁日志][缺少有效网关子设备拓扑，暂不关联][eventId={}, gateway={}, child={}]",
                    event.getId(), event.getGatewayMac(), decoded.lockMac);
            throw new IllegalStateException("当前网关/门锁无有效拓扑，等待拓扑恢复");
        }
        if (event.getStoreId() != null && topology.getStoreId() != null
                && !event.getStoreId().equals(topology.getStoreId())) return 3;
        if (event.getRoomId() != null && topology.getRoomId() != null
                && !event.getRoomId().equals(topology.getRoomId())) return 3;
        if (event.getDeviceId() != null && !event.getDeviceId().equals(topology.getChildDeviceId())) {
            log.warn("[自有门锁日志][事件与拓扑设备ID不一致][eventId={}]", event.getId());
            return 3;
        }
        IotDeviceAuthDO auth = authMapper.selectByProductKeyAndDeviceMac(event.getProductKey(), event.getGatewayMac());
        if (auth == null || !(Integer.valueOf(1).equals(auth.getAuthStatus())
                || Integer.valueOf(3).equals(auth.getAuthStatus()))) {
            log.warn("[自有门锁日志][网关授权不合法][eventId={}]", event.getId());
            return 3;
        }
        if (auth.getDeviceDbId() != null && topology.getGatewayDeviceId() != null
                && !auth.getDeviceDbId().equals(topology.getGatewayDeviceId())) {
            log.warn("[自有门锁日志][网关认证设备ID与拓扑不一致][eventId={}]", event.getId());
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
            throw new IllegalStateException("门锁尚未关联有效门店和房间");
        }
        StoreDO store = storeMapper.selectByIdAndDeletedFalse(storeId);
        if (store == null) {
            throw new IllegalStateException("门锁所属门店不存在或已删除，等待修复后重试");
        }
        // 部分旧网关认证行 iot_device_auth.tenant_id 为空：不能据此永久丢弃已校验拓扑的 C4/01。
        // 优先认证表中的租户；缺失时，仅从经 topology + room 一致性验证的门店补齐。
        // 双方都有且不相同则拒绝跨租户关联；双方都缺失时留在补偿队列，禁止使用默认租户。
        Long tenantId = resolveProjectionTenantId(auth.getTenantId(), store.getTenantId());
        if (tenantId == null) {
            throw new IllegalStateException("网关认证和所属门店均缺少租户ID，等待主数据修复");
        }
        if (auth.getTenantId() != null && store.getTenantId() != null
                && !auth.getTenantId().equals(store.getTenantId().longValue())) {
            log.warn("[自有门锁日志][网关认证和门店租户冲突][eventId={}, storeId={}]", event.getId(), storeId);
            return 3;
        }
        final Date received = date(event.getReceiveTime() == null ? LocalDateTime.now(CHINA) : event.getReceiveTime());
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
        u.setOnInsert("sendCmd", "B0".equals(decoded.cmd) ? String.format("%02X",decoded.instruction) : null);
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
        log.info("[自有门锁日志][Mongo投影完成][eventId={}, cmd={}, childMac={}, roomId={}, result={}]",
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
                throw new IllegalStateException("Mongo日志不存在，禁止生成飞房告警");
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
            log.info("[自有门锁日志][飞房检测完成][eventId={}, mongoLogId={}]", event.getId(), logDO.getId());
        } catch (RuntimeException ex) {
            String err = ex.getClass().getSimpleName() + ":" + ex.getMessage();
            markAlert(event.getId(), -1, err.substring(0, Math.min(err.length(), 240)));
            log.error("[自有门锁日志][飞房检测失败，留待重试][eventId={}]", event.getId(), ex);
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

    /** Automatic Mongo compensation; select pending durable MySQL rows even after process restart. */
    @Scheduled(fixedDelayString = "${lkl.self-iot.lock-log.retry-delay-ms:60000}")
    public void replayPending() {
        List<SelfIotDeviceEventDO> pending = eventMapper.selectList(new LambdaQueryWrapper<SelfIotDeviceEventDO>()
                .eq(SelfIotDeviceEventDO::getLogType,"C4")
                .eq(SelfIotDeviceEventDO::getLogSubType,"01")
                .and(w -> w.in(SelfIotDeviceEventDO::getLockLogSyncStatus, 0, -1)
                        .or(x -> x.eq(SelfIotDeviceEventDO::getLockLogSyncStatus, 1)
                                .and(y -> y.isNull(SelfIotDeviceEventDO::getLockLogAlertStatus)
                                        .or().in(SelfIotDeviceEventDO::getLockLogAlertStatus, 0, -1))))
                .eq(SelfIotDeviceEventDO::getDeleted,false)
                .orderByAsc(SelfIotDeviceEventDO::getId)
                .last("LIMIT 100"));
        for (SelfIotDeviceEventDO event : pending) projectSafely(event);
    }
}
