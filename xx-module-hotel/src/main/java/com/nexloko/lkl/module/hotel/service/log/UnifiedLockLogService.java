package com.nexloko.lkl.module.hotel.service.log;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.framework.tenant.core.util.TenantUtils;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LockLogEventReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LogSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogWindowRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mongo.log.UnifiedLockLogRepository;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import com.nexloko.lkl.module.hotel.enums.log.LockLogPlatformConstants;
import com.nexloko.lkl.module.hotel.service.alert.AlertEventService;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import com.nexloko.lkl.module.system.api.user.AdminUserApi;
import com.nexloko.lkl.module.system.api.user.dto.AdminUserRespDTO;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;

import javax.annotation.Resource;
import java.util.Collection;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.LOCK_PARAM_ERROR;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.SELF_IOT_STORE_FORBIDDEN;

@Service
@Slf4j
public class UnifiedLockLogService {

    private static final Set<String> CLIENTS = Set.of("B", "C", "PC", "UNKNOWN");
    private static final Set<String> INSTALL_ENTRYPOINTS = Set.of("deviceDetail", "lockInstallDebug", "BluetoothTest");
    private static final Instant MIN_TIME = Instant.parse("2020-01-01T00:00:00Z");
    private static final String BLE = "BLE";
    private static final String GATEWAY = "GATEWAY";
    private static final String BROADCAST = "BROADCAST";
    private static final String EXCHANGE = "EXCHANGE";

    @Resource
    private UnifiedLockLogRepository repository;
    @Resource
    private RoomDeviceBindMapper bindMapper;
    @Resource
    private RoomMapper roomMapper;
    @Resource
    private StoreMapper storeMapper;
    @Resource
    private UserStoreService userStoreService;
    @Resource
    private AdminUserApi adminUserApi;
    @Resource
    private LockBroadcastSnapshotService snapshotService;
    @Resource
    private AlertEventService alertEventService;
    @Resource
    private LockLogTenantPolicy tenantPolicy;

    public void recordFromB(LockLogEventReqVO req, boolean broadcast) {
        Long userId = SecurityFrameworkUtils.getLoginUserId();
        if (userId == null) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
        String mac = requireMac(req.getMac());
        Target target = resolveMobileTarget(req, mac, "B");
        AdminUserRespDTO user = !broadcast ? adminUserApi.getUser(userId) : null;
        recordMobile(req, target, broadcast, user == null ? null : user.getMobile());
    }

    public void recordFromProfile(LockLogEventReqVO req, boolean broadcast) {
        if (req.getStoreId() == null || req.getRoomId() == null) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
        StoreDO store = storeMapper.selectById(req.getStoreId());
        if (store == null || store.getTenantId() == null || Boolean.TRUE.equals(store.getDeleted())) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
        String mac = requireMac(req.getMac());
        TenantUtils.execute(store.getTenantId().longValue(), () -> {
            Target target = resolveMobileTarget(req, mac, "C");
            recordMobile(req, target, broadcast, req.getOperatorPhone());
        });
    }

    public void projectLegacyProfileBroadcast(LogDO saved) {
        if (saved == null || saved.getStoreId() == null || saved.getDeviceId() == null
                || saved.getCreateTime() == null || !Integer.valueOf(2).equals(saved.getType())
                || !StrUtil.equalsIgnoreCase(saved.getCmd(), "broadcast")
                || !LockLogPlatformConstants.PLATFORM_C_CLIENT.equals(saved.getPlatformSource())
                || StrUtil.equalsIgnoreCase(saved.getLogScene(), LockLogPlatformConstants.LOG_SCENE_FACTORY_TEST)) {
            return;
        }
        String hex = UnifiedLockLogProtocol.packet(saved.getContentStr());
        if (hex == null) {
            hex = UnifiedLockLogProtocol.packet(saved.getContent());
        }
        String mac = UnifiedLockLogProtocol.mac(saved.getDeviceMac());
        if (UnifiedLockLogProtocol.broadcast(hex, mac) == null) {
            return;
        }
        StoreDO store = storeMapper.selectById(saved.getStoreId());
        if (store == null || store.getTenantId() == null || Boolean.TRUE.equals(store.getDeleted())
                || (saved.getTenantId() != null && !saved.getTenantId().equals(store.getTenantId().longValue()))) {
            return;
        }
        // 旧 C 端桥接的 deviceId 存放房间 ID。快照服务会再次核对当前房间门锁绑定。
        String verifiedHex = hex;
        TenantUtils.execute(store.getTenantId().longValue(),
                () -> snapshotService.update(store.getId(), saved.getDeviceId(), mac, verifiedHex, saved.getCreateTime()));
    }

    public void recordGatewayExchange(Long tenantId, Long storeId, Long deviceId, String room, String mac,
                                      String sourceClient, String exchangeId, String direction, String rawHex, Instant at) {
        recordGatewayExchange(tenantId, storeId, deviceId, room, mac, sourceClient, exchangeId, exchangeId,
                direction, rawHex, at);
    }

    public void recordGatewayExchange(Long tenantId, Long storeId, Long deviceId, String room, String mac,
                                      String sourceClient, String exchangeId, String eventId, String direction,
                                      String rawHex, Instant at) {
        if (tenantId == null || storeId == null || StrUtil.isBlank(exchangeId)) {
            throw exception(LOCK_PARAM_ERROR, "网关日志缺少可核验的门店或关联编号");
        }
        Target target = new Target(tenantId, storeId, null, deviceId, room, requireMac(mac), normalizeClient(sourceClient), GATEWAY);
        String hex = requireFrame(rawHex, direction);
        storeFrame(target, exchangeId, eventId, "SEND".equals(direction), hex, at, null, null, null, null);
    }

    public void recordGatewaySend(Long tenantId, Long storeId, Long deviceId, String room, String mac,
                                  String sourceClient, String exchangeId, String rawHex, Instant at,
                                  LogSaveReqVO legacy) {
        if (tenantId == null || storeId == null || StrUtil.isBlank(exchangeId)) {
            throw exception(LOCK_PARAM_ERROR, "网关下发缺少可核验的门店或关联编号");
        }
        Target target = new Target(tenantId, storeId, null, deviceId, room, requireMac(mac), normalizeClient(sourceClient), GATEWAY);
        storeFrame(target, exchangeId, exchangeId, true, requireFrame(rawHex, "SEND"), at, null,
                legacy == null ? null : legacy.getPhone(), null, legacy);
    }

    public void recordGatewayEvent(Long tenantId, Long storeId, Long deviceId, String room, String mac,
                                   String sourceClient, String eventId, String rawHex, Instant at) {
        if (tenantId == null || storeId == null || StrUtil.isBlank(eventId)) {
            throw exception(LOCK_PARAM_ERROR, "网关日志缺少可核验的门店或事件编号");
        }
        Target target = new Target(tenantId, storeId, null, deviceId, room, requireMac(mac), normalizeClient(sourceClient), GATEWAY);
        storeFrame(target, null, eventId, false, requireFrame(rawHex, "REPLY"), at, null, null, null, null);
    }

    public void recordGatewayReplyToExchange(Long tenantId, Long storeId, Long deviceId, String room, String mac,
                                             String exchangeId, String eventId, String rawHex, Instant at) {
        if (!tryRecordGatewayReplyToExchange(tenantId, storeId, deviceId, room, mac, exchangeId, eventId, rawHex, at)) {
            recordGatewayEvent(tenantId, storeId, deviceId, room, mac, "UNKNOWN", eventId, rawHex, at);
        }
    }

    public boolean tryRecordGatewayReplyToExchange(Long tenantId, Long storeId, Long deviceId, String room, String mac,
                                                   String exchangeId, String eventId, String rawHex, Instant at) {
        String address = requireMac(mac);
        String reply = requireFrame(rawHex, "REPLY");
        String serial = UnifiedLockLogProtocol.sequence(reply);
        if (!reply.startsWith("B4") || serial == null) return false;
        Document send = repository.findGatewaySend(tenantId, storeId, address, exchangeId, serial, Date.from(at));
        Document sent = send == null ? null : send.get("send", Document.class);
        String originalHex = sent == null ? null : sent.getString("raw_hex");
        if (!UnifiedLockLogProtocol.isRcuCommand(originalHex) || !serial.equals(UnifiedLockLogProtocol.sequence(originalHex))) {
            return false;
        }
        Target target = new Target(tenantId, storeId, null, deviceId, room, address,
                normalizeClient(send.getString("source_client")), GATEWAY);
        storeFrame(target, send.getString("exchange_id"), eventId, false, reply,
                at, null, null, null, null);
        return true;
    }

    public PageResult<UnifiedLockLogRespVO> page(UnifiedLockLogPageReqVO req, int exportLimit) {
        SearchScope scope = prepareSearch(req);
        return repository.page(req, tenantPolicy.queryTenantId(), scope.stores(), scope.prefix(), exportLimit);
    }

    public UnifiedLockLogWindowRespVO window(UnifiedLockLogPageReqVO req) {
        SearchScope scope = prepareSearch(req);
        return repository.window(req, tenantPolicy.queryTenantId(), scope.stores(), scope.prefix());
    }

    public long count(UnifiedLockLogPageReqVO req) {
        SearchScope scope = prepareSearch(req);
        return repository.count(req, tenantPolicy.queryTenantId(), scope.stores(), scope.prefix());
    }

    private SearchScope prepareSearch(UnifiedLockLogPageReqVO req) {
        validateRange(req.getPowerMin(), req.getPowerMax(), "电量");
        validateRange(req.getRssiMin(), req.getRssiMax(), "RSSI");
        if (req.getCreateTime() == null || req.getCreateTime().length == 0
                || java.util.Arrays.stream(req.getCreateTime()).allMatch(Objects::isNull)) {
            LocalDateTime today = java.time.LocalDate.now(UnifiedLockLogProtocol.CHINA_ZONE).atStartOfDay();
            req.setCreateTime(new LocalDateTime[] {today.minusDays(10), today.plusDays(1).minusSeconds(1)});
        }
        if (req.getCreateTime().length > 1) {
            validateRange(req.getCreateTime()[0], req.getCreateTime()[1], "时间");
        }
        String prefix = UnifiedLockLogProtocol.searchPrefix(req.getCommandPrefix());
        if (!BROADCAST.equals(req.getLogKind()) && StrUtil.isNotBlank(req.getCommandPrefix()) && prefix == null) {
            throw exception(LOCK_PARAM_ERROR, "协议指令请输入 A1、A10C、B0 或 A1xx 等十六进制前缀");
        }
        if (!BROADCAST.equals(req.getLogKind())) {
            req.setSendCommandPrefix(sidePrefix(req.getSendCommandPrefix(), 'A'));
            req.setReplyCommandPrefix(sidePrefix(req.getReplyCommandPrefix(), 'B'));
            String serial = StrUtil.trimToNull(req.getMessageId());
            if (serial != null) {
                serial = serial.toUpperCase(java.util.Locale.ROOT).replaceFirst("^0X", "");
                if (!serial.matches("[0-9A-F]{1,6}")) {
                    throw exception(LOCK_PARAM_ERROR, "指令序号请输入 1 至 6 位十六进制字符");
                }
                if (!Boolean.TRUE.equals(req.getFuzzy())) {
                    serial = "0".repeat(6 - serial.length()) + serial;
                }
            }
            req.setMessageId(serial);
        }
        Collection<Long> stores;
        if (req.getStoreId() != null) {
            if (!userStoreService.hasStorePermission(req.getStoreId())) {
                throw exception(SELF_IOT_STORE_FORBIDDEN);
            }
            stores = List.of(req.getStoreId());
        } else {
            stores = userStoreService.getLoginAuthorizedStoreIds();
        }
        return new SearchScope(stores, prefix);
    }

    private record SearchScope(Collection<Long> stores, String prefix) { }

    private String sidePrefix(String input, char side) {
        if (StrUtil.isBlank(input)) return null;
        String prefix = UnifiedLockLogProtocol.searchPrefix(input);
        if (prefix == null || prefix.charAt(0) != side || prefix.length() < 2) {
            throw exception(LOCK_PARAM_ERROR, side == 'A' ? "下发指令请输入 A0、A2 或 A209 等前缀"
                    : "回包消息请输入 B0、B1 或 B104 等前缀");
        }
        return prefix;
    }

    private Target resolveMobileTarget(LockLogEventReqVO req, String mac, String source) {
        RoomDeviceBindDO bind = bindMapper.selectActiveByDeviceMac(mac);
        if (bind == null) {
            bind = bindMapper.selectLatestActiveByDeviceIdentity(null, mac);
        }
        Long storeId = bind == null ? req.getStoreId() : bind.getStoreId();
        if (storeId == null || (req.getStoreId() != null && !Objects.equals(req.getStoreId(), storeId))
                || ("B".equals(source) && !userStoreService.hasStorePermission(storeId))) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
        StoreDO store = storeMapper.selectById(storeId);
        if (store == null || Boolean.TRUE.equals(store.getDeleted())) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
        Long tenant = tenantPolicy.storageTenantId(store.getTenantId());
        tenantPolicy.checkCurrentTenant(tenant);
        if (bind == null) {
            if (!"B".equals(source) || !isInstallation(req)) {
                throw exception(SELF_IOT_STORE_FORBIDDEN);
            }
            return new Target(tenant, storeId, null, null, null, mac, source, BLE);
        }
        if (!DeviceTypeEnum.isDoorLock(bind.getDeviceType()) || bind.getRoomId() == null
                || (req.getRoomId() != null && !Objects.equals(req.getRoomId(), bind.getRoomId()))) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
        RoomDO room = roomMapper.selectByIdAndStoreId(bind.getRoomId(), storeId);
        if (room == null || Boolean.TRUE.equals(room.getDeleted())) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
        return new Target(tenant, storeId, room.getId(), bind.getDeviceId(), room.getNum(), mac, source, BLE);
    }

    private boolean isInstallation(LockLogEventReqVO req) {
        return req.getStoreId() != null && req.getEntrypoint() != null && INSTALL_ENTRYPOINTS.contains(req.getEntrypoint());
    }

    private void recordMobile(LockLogEventReqVO req, Target target, boolean broadcast, String phone) {
        Instant at = observedAt(req.getObservedAt());
        if (broadcast) {
            recordBroadcast(req, target, at);
            return;
        }
        String hex = requireFrame(req.getRawHex(), req.getDirection());
        boolean send = "SEND".equals(req.getDirection());
        if (UnifiedLockLogProtocol.containsMismatchedMac(hex, target.mac())) {
            throw exception(LOCK_PARAM_ERROR, "回包中的 MAC 与门锁不一致");
        }
        if (send && StrUtil.isBlank(req.getExchangeId())) {
            throw exception(LOCK_PARAM_ERROR, "下发缺少关联编号");
        }
        String correlation = UnifiedLockLogProtocol.bleCorrelation(hex, target.mac(), send);
        String eventId = StrUtil.blankToDefault(req.getEventId(), req.getExchangeId());
        if (eventId == null) {
            throw exception(LOCK_PARAM_ERROR, "日志缺少事件编号");
        }
        String group = StrUtil.isNotBlank(req.getExchangeId()) && correlation != null
                ? req.getExchangeId() + ":" + correlation : null;
        storeFrame(target, group, eventId, send, hex, at, req.getEntrypoint(), phone, req.getExchangeId(), null);
    }

    /** Called after the gateway processor has verified the gateway, topology, tenant and room. */
    public void recordGatewayBroadcast(Long tenantId, Long storeId, Long roomId, Long deviceId, String room,
                                       String mac, Long uplinkId, String rawHex, Integer rssi, Instant at) {
        Target target = new Target(tenantId, storeId, roomId, deviceId, room, requireMac(mac), "UNKNOWN", GATEWAY);
        LockLogEventReqVO req = new LockLogEventReqVO();
        req.setRawHex(rawHex);
        req.setEventId("mqtt-adv-" + uplinkId);
        req.setRssi(rssi);
        req.setEntrypoint("gatewayBroadcast");
        TenantUtils.execute(tenantId, () -> recordBroadcast(req, target, at));
    }

    private void recordBroadcast(LockLogEventReqVO req, Target target, Instant at) {
        String hex = UnifiedLockLogProtocol.packet(req.getRawHex());
        if (hex == null || StrUtil.isBlank(req.getEventId())) {
            throw exception(LOCK_PARAM_ERROR, "广播需要有效的原始十六进制和事件编号");
        }
        if (UnifiedLockLogProtocol.isFactoryBroadcast(hex)) {
            return;
        }
        UnifiedLockLogProtocol.Broadcast fields = UnifiedLockLogProtocol.broadcast(hex, target.mac());
        if (UnifiedLockLogProtocol.broadcastFrame(hex) != null && fields == null) {
            throw exception(LOCK_PARAM_ERROR, "广播中的 MAC 与门锁不一致");
        }
        Document document = identity(target, BROADCAST, req.getEventId(), at)
                .append("event_id", req.getEventId()).append("raw_hex", hex)
                .append("rssi", req.getRssi()).append("scan_session_id", req.getScanSessionId())
                .append("entrypoint", req.getEntrypoint()).append("cmd", "ADV").append("type", 2)
                .append("contentStr", hex).append("update_time", new Date());
        if (fields != null) {
            document.append("protocol", fields.protocol()).append("hardware", fields.hardware())
                    .append("firmware", fields.firmware()).append("power", fields.power());
        }
        Document saved = repository.insertBroadcast(document);
        if (saved == null || !hex.equals(saved.getString("raw_hex")) || Boolean.TRUE.equals(saved.getBoolean("deleted"))) {
            throw exception(LOCK_PARAM_ERROR, "广播事件编号重复");
        }
        log.info("统一门锁广播已入库: tenantEnabled={}, tenantId={}, sourceClient={}, storeId={}, roomId={}, mac={}, eventId={}, logId={}",
                tenantPolicy.isEnabled(), target.tenantId(), target.client(), target.storeId(), target.roomId(),
                target.mac(), req.getEventId(), saved.getString("_id"));
        if (fields != null && target.roomId() != null) {
            LocalDateTime atBeijing = LocalDateTime.ofInstant(saved.getDate("create_time").toInstant(), UnifiedLockLogProtocol.CHINA_ZONE);
            snapshotService.update(target.storeId(), target.roomId(), target.mac(), hex, atBeijing);
        }
    }

    private void storeFrame(Target target, String group, String eventId, boolean send, String hex, Instant at,
                            String entrypoint, String phone, String incidentId, LogSaveReqVO legacy) {
        String cmd = hex.substring(0, 2);
        String commandCode = UnifiedLockLogProtocol.commandCode(hex);
        String physicalKey = !send && ("B1".equals(cmd) || "B5".equals(cmd)) ? "physical:" + digest(hex) : null;
        String independent = physicalKey == null ? (send ? "send:" : "reply:") + eventId : physicalKey;
        String side = send ? "send" : group != null && "B2".equals(cmd) ? "reply_b2" : "reply";
        Date date = Date.from(at);
        Document frame = new Document("event_id", eventId).append("raw_hex", hex)
                .append("cmd", cmd).append("command_code", commandCode)
                .append("prefixes", UnifiedLockLogProtocol.prefixes(commandCode))
                .append("message_id", UnifiedLockLogProtocol.sequence(hex))
                .append("observed_at", date).append("entrypoint", entrypoint);
        Document legacyFields = new Document("cmd", cmd).append("type", send ? 1 : 2)
                .append("contentStr", hex).append("messageId", frame.getString("message_id"));
        if (("B1".equals(cmd) || "B5".equals(cmd)) && hex.length() == 40) {
            // Legacy alert consumers still use the lock history sequence for deduplication.
            String recordSequence = hex.substring(10, 16);
            legacyFields.append("messageId", recordSequence).append("recordMessageId", recordSequence);
        }
        if (send && StrUtil.isNotBlank(phone)) {
            legacyFields.append("phone", phone);
        }
        if (legacy != null) {
            legacyFields.append("log_scene", legacy.getLogScene()).append("source", legacy.getSource())
                    .append("functionMode", legacy.getFunctionMode());
            if (StrUtil.isNotBlank(legacy.getMessageId())) {
                legacyFields.put("messageId", legacy.getMessageId());
            }
        }
        LocalDateTime physicalTime = !send && target.roomId() != null ? UnifiedLockLogProtocol.physicalTime(hex) : null;
        if (physicalTime != null) {
            legacyFields.append("lock_event_time", Date.from(physicalTime.atZone(UnifiedLockLogProtocol.CHINA_ZONE).toInstant()))
                    .append("physical_alert", true);
            if (StrUtil.isNotBlank(phone)) {
                legacyFields.append("phone", phone);
            }
        }
        Document doc = identity(target, EXCHANGE, group == null ? independent : "pair:" + group, at);
        if (group != null) {
            doc.append("exchange_id", incidentId == null ? group : incidentId);
        }
        if (legacy != null && StrUtil.isNotBlank(legacy.getPlatformSource())) {
            doc.put("platform_source", legacy.getPlatformSource());
        }
        Document saved = repository.writeFrame(doc, side, frame, legacyFields);
        if (group != null && !sameObservation(saved, side, frame)) {
            // A second response of a different type is retained on its own. It cannot displace the first acknowledgment.
            side = send ? "send" : "reply";
            saved = repository.writeFrame(identity(target, EXCHANGE, independent, at), side, frame, legacyFields);
        }
        if (!sameObservation(saved, side, frame)) {
            throw exception(LOCK_PARAM_ERROR, "日志事件编号重复");
        }
        if (physicalTime != null) {
            deliverPhysicalAlert(target.tenantId(), saved);
        }
    }

    private boolean sameObservation(Document saved, String side, Document frame) {
        Document stored = saved == null ? null : saved.get(side, Document.class);
        return stored != null && !Boolean.TRUE.equals(saved.getBoolean("deleted"))
                && Objects.equals(stored.getString("raw_hex"), frame.getString("raw_hex"));
    }

    @Scheduled(fixedDelayString = "${lkl.lock-log.alert-retry-ms:60000}")
    public void retryPhysicalAlerts() {
        for (Document pending : repository.pendingAlerts(Date.from(Instant.now().minusSeconds(30)))) {
            try {
                deliverPhysicalAlert(pending.getLong("tenant_id"), pending);
            } catch (RuntimeException retryLater) {
                // The observation already exists in Mongo. The next cycle can retry the alert.
            }
        }
    }

    private void deliverPhysicalAlert(Long tenant, Document document) {
        String id = document.getString("_id");
        Date lease = new Date();
        if (!repository.claimAlert(id, lease, Date.from(lease.toInstant().minusSeconds(180)))) {
            return;
        }
        boolean completed = false;
        try {
            LogDO ruleInput = repository.physicalLog(document);
            TenantUtils.execute(tenant, () -> alertEventService.detectByLockLogStrict(ruleInput));
            completed = true;
        } catch (Exception ex) {
            log.warn("统一门锁日志飞房识别失败, logId={}", id, ex);
            throw ex;
        } finally {
            repository.finishAlert(id, lease, completed);
        }
    }

    private Document identity(Target target, String kind, String key, Instant at) {
        String input = target.tenantId() + "/" + target.storeId() + "/" + target.mac() + "/"
                + target.client() + "/" + target.transport() + "/" + kind + "/" + key;
        Document doc = new Document("_id", "locklog:" + digest(input)).append("log_kind", kind)
                .append("tenant_id", target.tenantId()).append("store_id", target.storeId())
                .append("deviceId", target.deviceId()).append("room_id", target.roomId()).append("room", target.room())
                .append("deviceMac", target.mac()).append("source_client", target.client())
                .append("transport", target.transport()).append("platform_source", legacyPlatform(target))
                .append("create_time", Date.from(at)).append("deleted", false);
        if (EXCHANGE.equals(kind)) doc.put("query_version", 2);
        return doc;
    }

    private String legacyPlatform(Target target) {
        return switch (target.client()) {
            case "B" -> "B_CLIENT";
            case "C" -> GATEWAY.equals(target.transport()) ? "C_CLIENT_RCU" : "C_CLIENT";
            case "PC" -> "ADMIN";
            default -> "UNKNOWN";
        };
    }

    private String requireMac(String value) {
        String mac = UnifiedLockLogProtocol.mac(value);
        if (mac == null || "000000000000".equals(mac) || "FFFFFFFFFFFF".equals(mac)) {
            throw exception(LOCK_PARAM_ERROR, "门锁 MAC 无效");
        }
        return mac;
    }

    private String requireFrame(String value, String direction) {
        String hex = UnifiedLockLogProtocol.packet(value);
        if (hex == null || !UnifiedLockLogProtocol.isFrame(hex)
                || (!"SEND".equals(direction) && !"REPLY".equals(direction))
                || ("SEND".equals(direction) ? !hex.startsWith("A") : !hex.startsWith("B"))) {
            throw exception(LOCK_PARAM_ERROR, "门锁日志方向或原始报文不符合协议");
        }
        return hex;
    }

    private Instant observedAt(Long time) {
        Instant result = Instant.ofEpochMilli(time);
        if (result.isBefore(MIN_TIME) || result.isAfter(Instant.now().plus(5, ChronoUnit.MINUTES))) {
            throw exception(LOCK_PARAM_ERROR, "终端时间超出上报范围");
        }
        return result;
    }

    private String normalizeClient(String client) {
        return client != null && CLIENTS.contains(client) ? client : "UNKNOWN";
    }

    private <T extends Comparable<? super T>> void validateRange(T min, T max, String label) {
        if (min != null && max != null && min.compareTo(max) > 0) {
            throw exception(LOCK_PARAM_ERROR, label + "起点必须小于等于终点");
        }
    }

    private String digest(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private record Target(Long tenantId, Long storeId, Long roomId, Long deviceId, String room,
                          String mac, String client, String transport) { }
}
