package com.nexloko.lkl.module.hotel.service.iot.remote;

import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.framework.common.exception.ErrorCode;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants;
import lombok.extern.slf4j.Slf4j;
import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.SelfRemoteUnlockErrorCodeConstants.*;
import com.nexloko.lkl.module.hotel.commont.StorePermissionHelper;
import com.nexloko.lkl.module.hotel.commont.StoreRequestUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceAuthDO;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceEventMapper;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceEventDO;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceAuthMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfRemoteLockMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayCommandService;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayDynamicCommandRequest;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayDynamicCommandResult;
import com.nexloko.lkl.module.hotel.service.iot.status.GatewayOnlineGuardService;
import com.nexloko.lkl.module.hotel.service.selfiot.impl.SelfIotGatewayDispatchProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import java.time.Instant;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.ExecutionException;
import java.util.*;

/**
 * 自有MQTT门锁正式业务：严格的房间关系、源隔离、网关会话、门锁BLE状态校验。
 * HTTP返回只代表创建/投递命令，绝不代表门锁真正开门成功。
 */
@Slf4j
@Service
public class SelfRemoteLockServiceImpl implements SelfRemoteLockService {

    /**
     * 门锁正式业务的专用 Mapper。
     * 不能命名为 roomMapper：该名称已被房间模块 RoomMapper Bean 占用，
     * 此类依赖统一使用 @Autowired 按类型注入，避免旧的按名称注入造成跨模块 Bean 冲突。
     */
    @Autowired
    private SelfRemoteLockMapper selfRemoteLockMapper;
    @Autowired
    private StoreMapper storeMapper;
    @Autowired
    private SelfRemoteLockSequenceService sequenceService;
    @Autowired
    private SelfIotCommandMapper commandMapper;
    @Autowired
    private SelfIotDeviceEventMapper eventMapper;
    @Autowired
    private IotDeviceAuthMapper authMapper;
    @Autowired
    private StorePermissionHelper scope;
    @Autowired
    private GatewayOnlineGuardService onlineGuard;
    @Autowired
    private GatewayCommandService commandService;
    @Autowired
    private SelfIotGatewayDispatchProperties gatewayDispatch;
    @Autowired
    private StringRedisTemplate redis;
    @Autowired
    private RemoteUnlockAckRegistry ackRegistry;
    @Autowired
    private VerifiedBleClockCache verifiedBleClockCache;
    /** 可选的运维紧急停用开关。无须配置门店/门锁额外协议表；默认启用。 */
    @Value("${lkl.self-iot.remote-unlock.enabled:true}")
    private boolean globallyEnabled;
    /** A4有效期最长30s（与BLE codec的约束一致）；须在A0完成后即时构造，不能预先缓存A4。 */
    @Value("${lkl.self-iot.remote-unlock.valid-seconds:30}")
    private int unlockValidSeconds;
    /** 是否先下发 A0 对时；仍然执行，不直接跳过。 */
    @Value("${lkl.self-iot.remote-unlock.pre-sync-enabled:true}")
    private boolean preSyncEnabled;
    /** false=只等待A0 MQTT Broker接收，立即发A4；true=原有A0/B0严格等待流程。 */
    @Value("${lkl.self-iot.remote-unlock.sync-await-b0-enabled:false}")
    private boolean syncAwaitB0Enabled;
    @Value("${lkl.self-iot.remote-unlock.sync-ack-timeout-ms:6000}")
    private long syncAckTimeoutMs;
    @Value("${lkl.self-iot.remote-unlock.max-clock-skew-seconds:20}")
    private long maxClockSkewSeconds;
    @Value("${lkl.self-iot.remote-unlock.ble-max-age-seconds:420}")
    private long lockAliveSeconds; // C1/01 默认每5分钟，上限7分钟（可按真实设备抖动调整）

    @Override
    public Map<Long, SelfRemoteLockAvailability> listRoomAvailability(Long storeId, List<Long> roomIds) {
        // requireStore(storeId);
        if (roomIds == null || roomIds.size() > 200)
            throw exception(REMOTE_UNLOCK_ROOM_IDS_INVALID);
        Map<Long, SelfRemoteLockAvailability> out = new LinkedHashMap<>();
        Map<String, Boolean> onlineCache = new HashMap<>();
        for (Long roomId : new LinkedHashSet<>(roomIds)) {
            if (roomId == null || roomId <= 0)
                continue;
            SelfRemoteLockAvailability item = new SelfRemoteLockAvailability();
            List<SelfRemoteLockView> gateways = selfRemoteLockMapper.selectBoundGateways(storeId, roomId);
            item.setSelf(!gateways.isEmpty());
            boolean gatewayOnline = false;
            for (SelfRemoteLockView gateway : gateways) {
                if (gatewayIsOnline(gateway.getGatewayDeviceId(), gateway.getGatewayMac(), onlineCache)) {
                    gatewayOnline = true;
                    break;
                }
            }
            item.setSelfOnline(gatewayOnline);
            item.setBeancomm(selfRemoteLockMapper.countBoundBeancomm(storeId, roomId) > 0);
            item.setBeancommOnline(selfRemoteLockMapper.countOnlineBeancomm(storeId, roomId) > 0);
            out.put(roomId, item);
        }
        return out;
    }

    @Override
    public List<SelfRemoteLockView> listRoomDevices(Long storeId, Long roomId) {
        requireStore(storeId);
        if (roomId == null || roomId <= 0)
            throw exception(REMOTE_UNLOCK_ROOM_ID_INVALID);
        return boundRoomDeviceViews(storeId, roomId);
    }

    /** 房态只读列表：先查有效房间绑定，再单独计算在线和开锁能力。 */
    private List<SelfRemoteLockView> boundRoomDeviceViews(Long storeId, Long roomId) {
        Map<String, Boolean> onlineCache = new HashMap<>();
        List<SelfRemoteLockView> result = new ArrayList<>();
        List<SelfRemoteLockView> gateways = selfRemoteLockMapper.selectBoundGateways(storeId, roomId);
        Map<Long, Boolean> onlineByGatewayId = new HashMap<>();
        for (SelfRemoteLockView gateway : gateways) {
            boolean online = gatewayIsOnline(gateway.getGatewayDeviceId(), gateway.getGatewayMac(), onlineCache);
            onlineByGatewayId.put(gateway.getGatewayDeviceId(), online);
            gateway.setGatewayOnly(true);
            gateway.setGatewayOnline(online);
            gateway.setReady(false);
            gateway.setUnlockEnabled(false);
            result.add(gateway);
        }
        StoreDO store = storeMapper.selectByIdAndDeletedFalse(storeId);
        for (SelfRemoteLockView lock : selfRemoteLockMapper.selectBoundRoomLocks(storeId, roomId)) {
            boolean gatewayOnline = Boolean.TRUE.equals(onlineByGatewayId.get(lock.getGatewayDeviceId()));
            boolean bleOnline = Integer.valueOf(1).equals(lock.getLockOnline())
                    && lock.getLockLastSeenTime() != null
                    && !lock.getLockLastSeenTime()
                            .isBefore(LocalDateTime.now().minusSeconds(Math.max(60, lockAliveSeconds)))
                    && !lock.getLockLastSeenTime().isAfter(LocalDateTime.now().plusMinutes(1));
            boolean ready = gatewayOnline && lock.isPhysicalConfirmed() && bleOnline;
            lock.setGatewayOnline(gatewayOnline);
            lock.setReady(ready);
            List<String> reasons = new ArrayList<>();
            if (!lock.isPhysicalConfirmed())
                reasons.add("门锁物理拓扑未确认");
            if (!gatewayOnline)
                reasons.add("网关离线或会话无效");
            if (!bleOnline)
                reasons.add("门锁BLE离线或心跳超时");
            reasons.addAll(unlockBlockReasons(store));
            lock.setUnlockEnabled(ready && reasons.isEmpty());
            lock.setUnlockDisabledReason(String.join("；", reasons));
            result.add(lock);
        }
        return result;
    }

    /** 会话核验失败时只影响当前在线态，不影响房间设备绑定可见性。 */
    private boolean gatewayIsOnline(Long gatewayId, String gatewayMac, Map<String, Boolean> cache) {
        if (gatewayId == null || gatewayMac == null || !gatewayMac.matches("(?i)[0-9a-f]{12}"))
            return false;
        IotDeviceAuthDO auth = authMapper.selectByDeviceDbId(gatewayId);
        if (auth == null || !Integer.valueOf(1).equals(auth.getAuthStatus())
                || !isGatewayProductMatched(auth.getProductKey()))
            return false;
        String key = auth.getProductKey() + ":" + gatewayMac;
        return cache.computeIfAbsent(key, ignored -> {
            try {
                return onlineGuard.query(auth.getProductKey(), gatewayMac).isOnline();
            } catch (RuntimeException ex) {
                log.warn("[房态设备][网关状态查询失败] gatewayMac={}", gatewayMac, ex);
                return false;
            }
        });
    }

    @Override
    public SelfRemoteLockSubmitResp unlock(Long storeId, Long roomId, Long lockDeviceId, boolean emergency) {
        return unlockCore(storeId, roomId, lockDeviceId, emergency, false, null);
    }

    /** 仅供已通过 127.0.0.1 本机桥接校验的 C端内部控制器调用，不复用管理员身份。 */
    public SelfRemoteLockSubmitResp unlockForInternal(Long storeId, Long roomId, Long lockDeviceId) {
        return unlockCore(storeId, roomId, lockDeviceId, false, true, null);
    }

    /** 传递前端一次点击的唯一请求号，随 A4 写入命令表，支持 Redis/HTTP 故障后找回原始命令。 */
    public SelfRemoteLockSubmitResp unlockForInternal(Long storeId, Long roomId, Long lockDeviceId,
                                                       String requestId) {
        if (requestId == null || !requestId.matches("[A-Za-z0-9_-]{8,100}"))
            throw exception(REMOTE_UNLOCK_REQUEST_ID_INVALID);
        return unlockCore(storeId, roomId, lockDeviceId, false, true, requestId);
    }

    public List<SelfRemoteLockView> listRoomDevicesForInternal(Long storeId, Long roomId) {
        if (storeId == null || storeId <= 0 || roomId == null || roomId <= 0)
            throw exception(REMOTE_UNLOCK_ROOM_ID_INVALID);
        return readyRoomDevices(storeId, roomId, new HashMap<>(), true);
    }

    private SelfRemoteLockSubmitResp unlockCore(Long storeId, Long roomId, Long lockDeviceId,
            boolean emergency, boolean internal, String clientRequestId) {
        final long unlockStartedNanos = System.nanoTime();
        if (internal) {
            if (storeId == null || storeId <= 0)
                throw exception(REMOTE_UNLOCK_STORE_ID_INVALID);
        } else {
            requireStore(storeId);
        }
        if (roomId == null || roomId <= 0)
            throw exception(REMOTE_UNLOCK_ROOM_ID_INVALID);
        if (lockDeviceId == null || lockDeviceId <= 0)
            throw exception(REMOTE_UNLOCK_LOCK_ID_INVALID);
        // 正式开锁只处理目标锁：避免 readyRoomDevices() 为同房间所有锁查询设备认证、
        // MQTT 会话，且 unlockCore() 再对目标网关重复查询一次。前端 MAC/ID 仍不被信任；
        // /open 先按服务端真实拓扑解析设备ID，此处再次核对同店/同房间/唯一绑定。
        SelfRemoteLockView selected = selectUnlockTarget(storeId, roomId, lockDeviceId);
        // 门店开关/门店码/基准ID只查一次，不重复 selectByIdAndDeletedFalse。
        StoreDO store = storeMapper.selectByIdAndDeletedFalse(storeId);
        ErrorCode dataIssue = unlockBlockCode(store);
        if (dataIssue != null)
            throw exception(dataIssue);
        String storeMarker = store.getCode().trim().toUpperCase(Locale.ROOT);
        final long baseId;
        try {
            baseId = readStoreBaseId(store);
        } catch (NumberFormatException ex) {
            throw exception(REMOTE_UNLOCK_BASE_ID_INVALID);
        }
        // 认证+在线状态只对目标网关核验一次；Dispatcher 在 publish 前仍有最终在线守卫。
        // 不能缓存/伪造在线结果，不能跳过心跳截止时间或真实会话检查。
        IotDeviceAuthDO auth = authMapper.selectByDeviceDbId(selected.getGatewayDeviceId());
        if (auth == null || !Integer.valueOf(1).equals(auth.getAuthStatus()) || auth.getProductKey() == null)
            throw exception(REMOTE_UNLOCK_GATEWAY_AUTH_INVALID);
        requireGatewayProductMatchesDispatcher(auth.getProductKey());
        GatewayOnlineGuardService.GatewayOnlineSnapshot gatewaySession =
                requireGatewayOnline(auth.getProductKey(), selected.getGatewayMac());
        final long precheckMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - unlockStartedNanos);
        if (unlockValidSeconds < 5 || unlockValidSeconds > 30)
            throw exception(REMOTE_UNLOCK_PROTOCOL_INVALID);
        // 同一把锁设置短暂的服务端冷却窗口，防止浏览器多开/重复点击触发多条不可幂等开锁。
        Boolean acquired;
        try {
            acquired = redis.opsForValue().setIfAbsent(
                    "lkl:lock:remote:cooldown:" + selected.getLockMac(), "1", Duration.ofSeconds(5));
        } catch (RuntimeException ex) {
            log.error("[remoteUnlock][cooldown storage failed][storeId={}, roomId={}, lockDeviceId={}]",
                    storeId, roomId, lockDeviceId, ex);
            throw exception(REMOTE_UNLOCK_REDIS_ERROR);
        }
        if (!Boolean.TRUE.equals(acquired))
            throw exception(REMOTE_UNLOCK_TOO_FREQUENT);
        // A0对时使用真正UTC；快速模式仅等待A0发布到Broker，不等待A0的B0回执。
        // A4必须在A0已被Broker接受后生成，仍独立等待A4对应B0确认实际执行结果。
        boolean reusedVerifiedClock = false;
        boolean a0ConfirmedByB0 = false;
        String a0CommandNo = null;
        if (preSyncEnabled) {
            // 只复用曾经真实B0确认过的时钟凭据；快速提交的A0绝不冒充已验证时钟。
            reusedVerifiedClock = verifiedBleClockCache.isFresh(storeId, roomId,
                    selected.getGatewayMac(), selected.getLockMac(), storeMarker, gatewaySession);
            a0ConfirmedByB0 = reusedVerifiedClock;
            if (!reusedVerifiedClock) {
                a0CommandNo = syncBleClock(storeId, roomId, selected, storeMarker,
                        emergency, syncAwaitB0Enabled, internal);
                if (syncAwaitB0Enabled) {
                    // 严格模式：A0 B0成功及UTC漂移校验完成后，才允许写缓存。
                    verifiedBleClockCache.markVerified(storeId, roomId, selected.getGatewayMac(),
                            selected.getLockMac(), storeMarker, gatewaySession);
                    a0ConfirmedByB0 = true;
                }
            }
        }
        long syncFinishedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - unlockStartedNanos);
        // 复用 h_room.deviceNumber。使用单独 REQUIRES_NEW 事务完成原子序号递增与提交，
        // 避免多后台实例并发生成重复序号，并防止后续 MQTT 发布异常导致数据库序号回滚重用。
        String bleSequenceHex = sequenceService.nextSequenceHex(storeId, roomId);
        final long seq;
        try {
            seq = Long.parseLong(bleSequenceHex, 16);
        } catch (NumberFormatException ex) {
            throw exception(REMOTE_UNLOCK_SEQUENCE_INVALID);
        }
        long issuedUtc = Instant.now().getEpochSecond();
        byte[] inner = BleA4UnlockCodec.build(selected.getLockMac(), storeMarker, seq,
                issuedUtc, unlockValidSeconds, emergency,
                baseId, 0, 0);
        // 使用公共GatewayCommandService动态组帧，不能携带预先拼接的外层commandId。
        String fullContent = selected.getLockMac() + BleA4UnlockCodec.hex(inner);
        GatewayDynamicCommandRequest req = new GatewayDynamicCommandRequest();
        req.setStoreId(storeId);
        req.setRoomId(roomId);
        req.setBindId(selected.getLockBindId());
        req.setDeviceId(selected.getLockDeviceId());
        req.setDeviceMac(selected.getLockMac());
        req.setGatewayDeviceId(selected.getGatewayDeviceId());
        req.setGatewayMac(selected.getGatewayMac());
        req.setCommandType("BLE_REMOTE_UNLOCK");
        req.setCommandName(emergency ? "门锁-应急开门" : "门锁-普通开门");
        req.setAction(emergency ? "remote_emergency_unlock" : "remote_normal_unlock");
        req.setSourceType("BUSINESS");
        if (internal) req.setSourceChannel("C_APP");
        req.setCmdTypeHex("F3");
        req.setCmdSubTypeHex("01");
        req.setContentHex(fullContent);
        req.setExpireSeconds(unlockValidSeconds);
        req.setResultMsg("远程开锁请求已受理；仅设备真实回执可证明物理开门");
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("operatorUserId", SecurityFrameworkUtils.getLoginUserId());
        if (clientRequestId != null) metadata.put("clientRequestId", clientRequestId);
        metadata.put("mode", emergency ? "EMERGENCY" : "NORMAL");
        metadata.put("bleSequence", seq);
        metadata.put("lockDeviceId", lockDeviceId);
        metadata.put("verifiedBaseId", baseId);
        metadata.put("bleSequenceHex", bleSequenceHex);
        metadata.put("validSeconds", unlockValidSeconds);
        metadata.put("issuedUtcSeconds", issuedUtc);
        metadata.put("validUntilUtcSeconds", issuedUtc + unlockValidSeconds);
        metadata.put("preSyncConfirmed", a0ConfirmedByB0);
        metadata.put("verifiedClockReused", reusedVerifiedClock);
        metadata.put("a0AckWaitSkipped", preSyncEnabled && !reusedVerifiedClock && !syncAwaitB0Enabled);
        metadata.put("a0CommandNo", a0CommandNo);
        metadata.put("a0SyncMode", !preSyncEnabled ? "DISABLED" : reusedVerifiedClock
                ? "VERIFIED_CLOCK_REUSED" : syncAwaitB0Enabled ? "WAIT_B0" : "BROKER_ONLY");
        metadata.put("protocolProfile", "BLE_A4_20B_F3_01");
        req.setBusinessMetadata(metadata);
        GatewayDynamicCommandResult sent;
        try {
            sent = commandService.submitDynamic(req);
        } catch (RuntimeException ex) {
            // 命令可能已持久化甚至已投递：不能在这里自动重试，不能向前端返回底层异常信息。
            log.error("[remoteUnlock][command submit uncertain][storeId={}, roomId={}, lockDeviceId={}, gatewayMac={}]",
                    storeId, roomId, lockDeviceId, selected.getGatewayMac(), ex);
            throw exception(REMOTE_UNLOCK_SUBMIT_UNCERTAIN);
        }
        if (sent == null || sent.getPersistedCommand() == null
                || sent.getPersistedCommand().getCommandNo() == null) {
            log.error(
                    "[remoteUnlock][command submit returned incomplete result][storeId={}, roomId={}, lockDeviceId={}]",
                    storeId, roomId, lockDeviceId);
            throw exception(REMOTE_UNLOCK_SUBMIT_UNCERTAIN);
        }
        // 重要：createAndDispatch() 的事务后审计/投递即使失败也可能返回已持久化对象。
        // 不能只凭 commandNo 将 A4 报为 BROKER 已接收；与 A0 一样读回最终发布状态。
        // 读取异常及未确认投递均视为 UNKNOWN，禁止原 requestId 自动重发 A4。
        final String a4CommandNo = sent.getPersistedCommand().getCommandNo();
        final SelfIotCommandDO submittedState;
        try {
            submittedState = commandMapper.selectByCommandNo(a4CommandNo);
        } catch (RuntimeException ex) {
            log.error("[remoteUnlock][A4_DELIVERY_LOOKUP_UNKNOWN][commandNo={}]", a4CommandNo, ex);
            throw exception(REMOTE_UNLOCK_SUBMIT_UNCERTAIN);
        }
        if (!a4DeliveryConfirmed(submittedState)) {
            log.warn("[remoteUnlock][A4_NOT_BROKER_CONFIRMED][commandNo={}, status={}, resultCode={}]; "
                            + "requestId可回查，禁止盲目重复A4",
                    a4CommandNo, submittedState == null ? null : submittedState.getStatus(),
                    submittedState == null ? null : submittedState.getResultCode());
            throw exception(REMOTE_UNLOCK_SUBMIT_UNCERTAIN);
        }
        SelfRemoteLockSubmitResp result = new SelfRemoteLockSubmitResp();
        result.setCommandNo(a4CommandNo);
        result.setProtocolCommandId(sent.getPersistedCommand().getProtocolCommandId());
        result.setState("SUBMITTED_NOT_PHYSICAL_SUCCESS");
        result.setMessage("开锁命令已提交，正在等待门锁B0执行回执；物理开门另以B1日志确认");
        log.info("[remoteUnlock][LATENCY_FAST_A0][gatewayMac={}, lockMac={}, commandNo={}, a0CommandNo={}, "
                        + "verifiedClockReused={}, a0ConfirmedByB0={}, syncAwaitB0={}, precheckMs={}, "
                        + "a0StageMs={}, a4SubmittedMs={}]",
                selected.getGatewayMac(), selected.getLockMac(), result.getCommandNo(), a0CommandNo,
                reusedVerifiedClock, a0ConfirmedByB0, syncAwaitB0Enabled, precheckMs,
                syncFinishedMs, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - unlockStartedNanos));
        return result;
    }

    /**
     * 开锁专用目标解析：查询唯一、已确认的物理拓扑 + 最新 BLE 心跳，
     * 而不是为房间中的全部门锁运行在线查询。失败时绝不创建命令。
     * 注意：本方法没有省略权限，门店权限由 requireStore/上游客人订单校验；
     * 网关设备认证、当前 MQTT 会话在调用处再次实时核验。
     */
    private SelfRemoteLockView selectUnlockTarget(Long storeId, Long roomId, Long lockDeviceId) {
        SelfRemoteLockView found = null;
        for (SelfRemoteLockView row : selfRemoteLockMapper.selectUnlockTargetCandidates(storeId, roomId, lockDeviceId)) {
            if (!Objects.equals(row.getLockDeviceId(), lockDeviceId)) continue;
            if (found != null) throw exception(REMOTE_UNLOCK_DUPLICATE_TOPOLOGY);
            found = row;
        }
        if (found == null)
            throw exception(resolveUnavailableLock(storeId, roomId, lockDeviceId));
        if (found.getGatewayDeviceId() == null || found.getLockDeviceId() == null
                || found.getGatewayMac() == null || found.getLockMac() == null
                || !found.getGatewayMac().matches("(?i)[0-9a-f]{12}")
                || !found.getLockMac().matches("(?i)[0-9a-f]{12}"))
            throw exception(REMOTE_UNLOCK_TOPOLOGY_NOT_READY);
        LocalDateTime now = LocalDateTime.now();
        if (!Integer.valueOf(1).equals(found.getLockOnline()) || found.getLockLastSeenTime() == null
                || found.getLockLastSeenTime().isBefore(now.minusSeconds(Math.max(60, lockAliveSeconds)))
                || found.getLockLastSeenTime().isAfter(now.plusMinutes(1)))
            throw exception(REMOTE_UNLOCK_BLE_OFFLINE);
        return found;
    }

    /**
     * A0 只对准门锁UTC，网关F1/0A的UTC+8是另一套线协议，二者不能混用。
     * 同一次点击最多下发一次A0和一次A4。waitB0=false时，仅等待本轮A0的Broker投递结果。
     * 注意：Broker接受不代表门锁时间已设置，必须确认设备固件对同主题指令按序处理。
     */
    private String syncBleClock(Long storeId, Long roomId, SelfRemoteLockView selected,
            String storeMarker, boolean emergency, boolean waitB0, boolean internal) {
        final String seqHex = sequenceService.nextSequenceHex(storeId, roomId);
        final long seq;
        try {
            seq = Long.parseLong(seqHex, 16);
        } catch (NumberFormatException ex) {
            throw exception(REMOTE_UNLOCK_SEQUENCE_INVALID);
        }
        long syncUtc = Instant.now().getEpochSecond();
        byte[] a0 = BleA4UnlockCodec.buildTimeSync(selected.getLockMac(), storeMarker, seq, syncUtc);
        GatewayDynamicCommandRequest req = new GatewayDynamicCommandRequest();
        req.setStoreId(storeId);
        req.setRoomId(roomId);
        req.setBindId(selected.getLockBindId());
        req.setDeviceId(selected.getLockDeviceId());
        req.setDeviceMac(selected.getLockMac());
        req.setGatewayDeviceId(selected.getGatewayDeviceId());
        req.setGatewayMac(selected.getGatewayMac());
        req.setCommandType("BLE_REMOTE_TIME_SYNC");
        req.setCommandName("门锁-开锁前A0对时");
        req.setAction("remote_unlock_sync_clock");
        req.setSourceType("BUSINESS");
        if (internal) req.setSourceChannel("C_APP");
        req.setCmdTypeHex("F3");
        req.setCmdSubTypeHex("01");
        req.setContentHex(selected.getLockMac() + BleA4UnlockCodec.hex(a0));
        req.setExpireSeconds(15);
        req.setResultMsg(waitB0 ? "A0对时已投递，等待目标门锁B0确认" : "A0对时已投递，B0结果异步记录");
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("bleSequence", seq);
        metadata.put("syncUtcSeconds", syncUtc);
        metadata.put("purpose", "PRE_REMOTE_UNLOCK_TIME_SYNC");
        metadata.put("emergency", emergency);
        metadata.put("a0WaitB0", waitB0);
        req.setBusinessMetadata(metadata);
        if (!waitB0) {
            // 同步提交至Dispatcher，并从DB验证发布结果；不能只相信submitDynamic非空。
            // A0的C4/B0仍通过原命令匹配器独立落库，绝不拿它当A4成功回执。
            return submitBleClockWithoutB0Wait(req, selected, seqHex);
        }
        // 严格模式：发布前订阅本轮A0；历史行为不变。
        CompletableFuture<RemoteUnlockAckRegistry.Ack> signal;
        try {
            signal = ackRegistry.register(selected.getGatewayMac(), selected.getLockMac(), 0xA0, seq);
        } catch (ServiceException | IllegalStateException ex) {
            throw exception(REMOTE_UNLOCK_SUBMIT_UNCERTAIN);
        }
        try {
            final GatewayDynamicCommandResult submitted;
            try {
                submitted = commandService.submitDynamic(req);
            } catch (RuntimeException ex) {
                log.error("[remoteUnlock][A0 sync submission uncertain][gatewayMac={}, lockMac={}]",
                        selected.getGatewayMac(), selected.getLockMac(), ex);
                throw exception(REMOTE_UNLOCK_SUBMIT_UNCERTAIN);
            }
            if (submitted == null || submitted.getPersistedCommand() == null
                    || submitted.getPersistedCommand().getCommandNo() == null) {
                throw exception(REMOTE_UNLOCK_SUBMIT_UNCERTAIN);
            }
            String commandNo = submitted.getPersistedCommand().getCommandNo();
            long timeout = Math.max(1000L, Math.min(syncAckTimeoutMs, 10000L));
            long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeout);
            while (System.nanoTime() < deadline) {
                RemoteUnlockAckRegistry.Ack ack = null;
                // 同实例立即收到 afterCommit 信号；无信号时约200ms查一次本轮命令终态，
                // 用于共享订阅其它实例消费的场景。绝不扫描最近60条C4事件。
                try {
                    long remaining = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
                    if (remaining <= 0)
                        break;
                    ack = signal.get(Math.min(200L, remaining), TimeUnit.MILLISECONDS);
                } catch (TimeoutException ignored) {
                    // 跨实例 DB fallback
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw exception(REMOTE_UNLOCK_CLOCK_SYNC_TIMEOUT);
                } catch (ExecutionException ex) {
                    throw exception(REMOTE_UNLOCK_CLOCK_SYNC_FAILED);
                }
                if (ack == null) {
                    SelfIotCommandDO saved = commandMapper.selectByCommandNo(commandNo);
                    if (saved != null && (Integer.valueOf(2).equals(saved.getStatus())
                            || Integer.valueOf(3).equals(saved.getStatus()))) {
                        ack = ackRegistry.fromPersistedCommand(commandNo, saved.getResultJson(), selected.getLockMac());
                        if (ack == null || saved.getResultCode() == null || !saved.getResultCode()
                                .equalsIgnoreCase(String.format("BLE_A0_%02X", ack.getB0().getResultCode()))) {
                            throw exception(REMOTE_UNLOCK_CLOCK_SYNC_FAILED);
                        }
                    }
                }
                if (ack == null)
                    continue;
                // 登记之前可能有其它实例的历史异步回包，必须再次核实唯一命令号和BLE序号。
                BleLockReplyCodec.B0 b0 = ack.getB0();
                if (!commandNo.equals(ack.getCommandNo()) || b0 == null
                        || b0.getInstruction() != 0xA0 || b0.getSequence() != seq)
                    continue;
                if (b0.getResultCode() != 1) {
                    log.warn("[remoteUnlock][A0 rejected][gatewayMac={}, lockMac={}, result={}]",
                            selected.getGatewayMac(), selected.getLockMac(), String.format("%02X", b0.getResultCode()));
                    throw exception(REMOTE_UNLOCK_CLOCK_SYNC_FAILED);
                }
                if (b0.getDeviceUtcSeconds() == 0 || ack.getReceivedAt() == null) {
                    throw exception(REMOTE_UNLOCK_CLOCK_DRIFT);
                }
                long receiveUtc = estimatedUtcAtReceive(ack.getReceivedAt());
                long skew = b0.getDeviceUtcSeconds() - receiveUtc;
                if (Math.abs(skew) > Math.max(5, maxClockSkewSeconds)) {
                    log.warn("[remoteUnlock][A0 clock skew][gatewayMac={}, lockMac={}, skewSeconds={}]",
                            selected.getGatewayMac(), selected.getLockMac(), skew);
                    throw exception(REMOTE_UNLOCK_CLOCK_DRIFT);
                }
                log.info("[remoteUnlock][A0 B0 confirmed][gatewayMac={}, lockMac={}, seq={}, notifyLatencyMs={}]",
                        selected.getGatewayMac(), selected.getLockMac(), seqHex,
                        TimeUnit.NANOSECONDS
                                .toMillis(System.nanoTime() - (deadline - TimeUnit.MILLISECONDS.toNanos(timeout))));
                return commandNo;
            }
            log.warn("[remoteUnlock][A0 B0 timeout][gatewayMac={}, lockMac={}, seq={}, timeoutMs={}]",
                    selected.getGatewayMac(), selected.getLockMac(), seqHex, timeout);
            throw exception(REMOTE_UNLOCK_CLOCK_SYNC_TIMEOUT);
        } finally {
            ackRegistry.unregister(selected.getGatewayMac(), selected.getLockMac(), 0xA0, seq, signal);
        }
    }

    /**
     * A0快速通道：只检查Broker已接收（或已提前收到A0成功B0），不等待门锁B0。
     * 重要：submitDynamic会先落库再由afterCommit进行Broker投递；发布失败通常只反映在DB，
     * 不会从submitDynamic抛出，因此必须再次查询持久化命令的真正发布状态。
     */
    private String submitBleClockWithoutB0Wait(GatewayDynamicCommandRequest request,
            SelfRemoteLockView selected, String seqHex) {
        GatewayDynamicCommandResult submitted;
        try {
            submitted = commandService.submitDynamic(request);
        } catch (RuntimeException ex) {
            log.error("[remoteUnlock][A0_FAST_SUBMIT_UNCERTAIN][gatewayMac={}, lockMac={}]",
                    selected.getGatewayMac(), selected.getLockMac(), ex);
            throw exception(REMOTE_UNLOCK_SUBMIT_UNCERTAIN);
        }
        if (submitted == null || submitted.getPersistedCommand() == null
                || submitted.getPersistedCommand().getCommandNo() == null) {
            throw exception(REMOTE_UNLOCK_SUBMIT_UNCERTAIN);
        }
        String commandNo = submitted.getPersistedCommand().getCommandNo();
        final SelfIotCommandDO stored;
        try {
            stored = commandMapper.selectByCommandNo(commandNo);
        } catch (RuntimeException ex) {
            log.error("[remoteUnlock][A0_FAST_STATUS_READ_UNCERTAIN][commandNo={}]", commandNo, ex);
            throw exception(REMOTE_UNLOCK_SUBMIT_UNCERTAIN);
        }
        if (!a0BrokerAccepted(stored)) {
            log.warn("[remoteUnlock][A0_FAST_PUBLISH_NOT_CONFIRMED][gatewayMac={}, lockMac={}, "
                            + "commandNo={}, status={}, resultCode={}]",
                    selected.getGatewayMac(), selected.getLockMac(), commandNo,
                    stored == null ? null : stored.getStatus(), stored == null ? null : stored.getResultCode());
            if (stored != null && Integer.valueOf(3).equals(stored.getStatus())
                    && stored.getResultCode() != null && stored.getResultCode().startsWith("BLE_A0_")) {
                throw exception(REMOTE_UNLOCK_CLOCK_SYNC_FAILED);
            }
            // 包括MQTT失败、发布结果未知、投递还在pending：不继续发A4，防止乱序/误开锁。
            throw exception(REMOTE_UNLOCK_SUBMIT_UNCERTAIN);
        }
        log.info("[remoteUnlock][A0_FAST_BROKER_ACCEPTED][gatewayMac={}, lockMac={}, seq={}, "
                        + "a0CommandNo={}, status={}, resultCode={}, waitB0=false]",
                selected.getGatewayMac(), selected.getLockMac(), seqHex, commandNo,
                stored.getStatus(), stored.getResultCode());
        return commandNo;
    }

    /**
     * 只有 MQTT 已被 Broker 接受，或 B0 已经由命令匹配器落为 A4 终态，才视为投递已确认。
     * 终态失败表示「A4已送到设备但设备拒绝」，不是物理开门成功。
     */
    static boolean a4DeliveryConfirmed(SelfIotCommandDO stored) {
        if (stored == null || stored.getStatus() == null || stored.getResultCode() == null)
            return false;
        if (Integer.valueOf(1).equals(stored.getStatus()))
            return "BROKER_ACCEPTED".equals(stored.getResultCode());
        return (Integer.valueOf(2).equals(stored.getStatus()) || Integer.valueOf(3).equals(stored.getStatus()))
                && stored.getResultCode().matches("(?i)BLE_A4_[0-9A-F]{2}");
    }

    /** 必须是真实发布到Broker或已收到本轮A0成功B0；仅有持久化/处理中状态不算成功。 */
    static boolean a0BrokerAccepted(SelfIotCommandDO stored) {
        if (stored == null || stored.getStatus() == null) return false;
        if (Integer.valueOf(1).equals(stored.getStatus())) {
            return "BROKER_ACCEPTED".equals(stored.getResultCode());
        }
        return Integer.valueOf(2).equals(stored.getStatus())
                && "BLE_A0_01".equalsIgnoreCase(stored.getResultCode());
    }

    /** DB中receive_time是LocalDateTime；使用同一JVM本地钟的年龄差，避免服务器时区重复+8小时。 */
    private long estimatedUtcAtReceive(LocalDateTime receiveTime) {
        return Instant.now().getEpochSecond() - ChronoUnit.SECONDS.between(receiveTime, LocalDateTime.now());
    }

    private List<SelfRemoteLockView> readyRoomDevices(Long storeId, Long roomId,
            Map<String, Boolean> onlineCache, boolean evaluateUnlock) {
        List<SelfRemoteLockView> result = new ArrayList<>();
        // 入口批量查询只需要物理拓扑与在线状态，不读取门锁的Redis序号，避免200间房高频查Redis。
        StoreDO store = evaluateUnlock ? storeMapper.selectByIdAndDeletedFalse(storeId) : null;
        for (SelfRemoteLockView row : selfRemoteLockMapper.selectRoomCandidates(storeId, roomId)) {
            if (row.getGatewayDeviceId() == null || row.getLockDeviceId() == null ||
                    row.getGatewayMac() == null || row.getLockMac() == null ||
                    !row.getGatewayMac().matches("(?i)[0-9a-f]{12}") ||
                    !row.getLockMac().matches("(?i)[0-9a-f]{12}"))
                continue;
            // 必须明确由网关报告此门锁BLE已连接；无报告、不新鲜都视为离线。
            if (!Integer.valueOf(1).equals(row.getLockOnline()) || row.getLockLastSeenTime() == null ||
                    row.getLockLastSeenTime().isBefore(LocalDateTime.now().minusSeconds(Math.max(60, lockAliveSeconds)))
                    ||
                    row.getLockLastSeenTime().isAfter(LocalDateTime.now().plusMinutes(1)))
                continue;
            IotDeviceAuthDO auth = authMapper.selectByDeviceDbId(row.getGatewayDeviceId());
            if (auth == null || !Integer.valueOf(1).equals(auth.getAuthStatus()) || auth.getProductKey() == null)
                continue;
            if (!isGatewayProductMatched(auth.getProductKey()))
                continue;
            String key = auth.getProductKey() + ":" + row.getGatewayMac();
            boolean online = onlineCache.computeIfAbsent(key, k -> {
                try {
                    return onlineGuard.query(auth.getProductKey(), row.getGatewayMac()).isOnline();
                } catch (Exception ex) {
                    return false;
                }
            });
            if (!online)
                continue;
            row.setReady(true);
            if (evaluateUnlock) {
                List<String> blocked = unlockBlockReasons(store);
                row.setUnlockEnabled(blocked.isEmpty());
                row.setUnlockDisabledReason(String.join("；", blocked));
            }
            result.add(row);
        }
        return result;
    }

    /** 对UI仍返回可读提示，提示来源统一由错误码登记表提供，绝不拼接运行时异常。 */
    private List<String> unlockBlockReasons(StoreDO store) {
        ErrorCode code = unlockBlockCode(store);
        return code == null ? Collections.emptyList() : Collections.singletonList(code.getMsg());
    }

    /** 开锁业务前置检查依赖的唯一错误码映射。 */
    private ErrorCode unlockBlockCode(StoreDO store) {
        if (!globallyEnabled)
            return REMOTE_UNLOCK_DISABLED;
        if (store == null)
            return REMOTE_UNLOCK_STORE_NOT_FOUND;
        if (store.getCode() == null || !store.getCode().trim().matches("(?i)[0-9a-f]{12}"))
            return REMOTE_UNLOCK_STORE_MARKER_INVALID;
        String base = cleanHex(store.getBaseIdCustomer());
        if (!base.isEmpty() && (base.length() > 8 || !base.matches("(?i)[0-9a-f]{1,8}")))
            return REMOTE_UNLOCK_BASE_ID_INVALID;
        return null;
    }

    /**
     * 只有物理拓扑里存在目标锁时，才诊断 BLE/MQTT 状态；不把其它房间或其它锁的信息暴露给调用者。
     * readyRoomDevices 已做实时检查，这里仅用于失败时给出稳定、可处理的错误码。
     */
    private ErrorCode resolveUnavailableLock(Long storeId, Long roomId, Long lockDeviceId) {
        for (SelfRemoteLockView row : selfRemoteLockMapper.selectUnlockTargetCandidates(storeId, roomId, lockDeviceId)) {
            if (!Objects.equals(row.getLockDeviceId(), lockDeviceId))
                continue;
            if (!Integer.valueOf(1).equals(row.getLockOnline()) || row.getLockLastSeenTime() == null
                    || row.getLockLastSeenTime()
                            .isBefore(LocalDateTime.now().minusSeconds(Math.max(60, lockAliveSeconds)))
                    || row.getLockLastSeenTime().isAfter(LocalDateTime.now().plusMinutes(1))) {
                return REMOTE_UNLOCK_BLE_OFFLINE;
            }
            IotDeviceAuthDO auth = authMapper.selectByDeviceDbId(row.getGatewayDeviceId());
            if (auth == null || !Integer.valueOf(1).equals(auth.getAuthStatus()) || auth.getProductKey() == null)
                return REMOTE_UNLOCK_GATEWAY_AUTH_INVALID;
            if (!isGatewayProductMatched(auth.getProductKey()))
                return REMOTE_UNLOCK_PRODUCT_MISMATCH;
            requireGatewayOnline(auth.getProductKey(), row.getGatewayMac());
            // 例如MAC格式有误等，不进行任何不安全的猜测或下发。
            return REMOTE_UNLOCK_TOPOLOGY_NOT_READY;
        }
        return REMOTE_UNLOCK_TOPOLOGY_NOT_READY;
    }

    /** 复用网关在线判定，但统一为正式远程开锁的安全错误码。 */
    private GatewayOnlineGuardService.GatewayOnlineSnapshot requireGatewayOnline(String productKey, String gatewayMac) {
        try {
            return onlineGuard.requireOnline(productKey, gatewayMac);
        } catch (ServiceException ex) {
            if (Objects.equals(ex.getCode(), IotMqttErrorCodeConstants.IOT_GATEWAY_OFFLINE.getCode()))
                throw exception(REMOTE_UNLOCK_GATEWAY_OFFLINE);
            if (Objects.equals(ex.getCode(), IotMqttErrorCodeConstants.IOT_GATEWAY_NOT_IN_STOCK.getCode()))
                throw exception(REMOTE_UNLOCK_GATEWAY_NOT_IN_STOCK);
            log.warn("[remoteUnlock][gateway online validation rejected][gatewayMac={}, code={}]", gatewayMac,
                    ex.getCode());
            throw exception(REMOTE_UNLOCK_GATEWAY_STATUS_FAILED);
        } catch (RuntimeException ex) {
            log.error("[remoteUnlock][gateway online validation failed][gatewayMac={}]", gatewayMac, ex);
            throw exception(REMOTE_UNLOCK_GATEWAY_STATUS_FAILED);
        }
    }

    private long readStoreBaseId(StoreDO store) {
        String base = cleanHex(store.getBaseIdCustomer());
        // 与 profileapi APPController A4 分支一致：未设置时使用 00000000。
        // 若门锁当前实际基准ID比零大，门锁将通过 B0 E6 拒绝开锁；不可伪造成功。
        return base.isEmpty() ? 0L : Long.parseLong(base, 16);
    }

    private String cleanHex(String source) {
        if (source == null)
            return "";
        String s = source.trim();
        if (s.startsWith("0x") || s.startsWith("0X"))
            s = s.substring(2);
        return s.toUpperCase(Locale.ROOT);
    }

    private boolean isGatewayProductMatched(String productKey) {
        return "mqtt".equalsIgnoreCase(gatewayDispatch.getChannel()) &&
                gatewayDispatch.getProductKey() != null &&
                gatewayDispatch.getProductKey().equalsIgnoreCase(productKey);
    }

    private void requireGatewayProductMatchesDispatcher(String productKey) {
        if (!isGatewayProductMatched(productKey))
            throw exception(REMOTE_UNLOCK_PRODUCT_MISMATCH);
    }

    /**
     * 少量异常场景的 DB 恢复通道：只查询当前门店、房间、门锁近 10 分钟的有限候选，
     * 由 payload_json.businessMetadata.clientRequestId 做精确匹配。
     * 不把 Redis 丢失或 HTTP 响应丢失解释为 A4 未提交，也不扫描整张命令表。
     */
    @SuppressWarnings("unchecked")
    public String findInternalCommandNoByRequestId(Long storeId, Long roomId, String lockMac, String requestId) {
        if (storeId == null || roomId == null || lockMac == null || requestId == null
                || !lockMac.matches("(?i)[0-9A-F]{12}") || !requestId.matches("[A-Za-z0-9_-]{8,100}"))
            return null;
        List<SelfIotCommandDO> candidates = commandMapper.selectList(
                new LambdaQueryWrapper<SelfIotCommandDO>()
                        .eq(SelfIotCommandDO::getStoreId, storeId)
                        .eq(SelfIotCommandDO::getRoomId, roomId)
                        .eq(SelfIotCommandDO::getDeviceMac, lockMac.toUpperCase(Locale.ROOT))
                        .eq(SelfIotCommandDO::getAction, "remote_normal_unlock")
                        .eq(SelfIotCommandDO::getDeleted, false)
                        .ge(SelfIotCommandDO::getCreateTime, LocalDateTime.now().minusMinutes(10))
                        .orderByDesc(SelfIotCommandDO::getId).last("LIMIT 100"));
        String result = null;
        for (SelfIotCommandDO command : candidates) {
            try {
                Map<String, Object> payload = JsonUtils.parseObject(command.getPayloadJson(), Map.class);
                Object meta = payload == null ? null : payload.get("businessMetadata");
                if (!(meta instanceof Map) || !requestId.equals(((Map<?, ?>) meta).get("clientRequestId")))
                    continue;
                if (result != null && !result.equals(command.getCommandNo())) {
                    log.error("[remoteUnlock][duplicate requestId persisted][storeId={}, roomId={}]", storeId, roomId);
                    return null; // 歧义时 fail-closed，不返回其它开锁命令。
                }
                result = command.getCommandNo();
            } catch (RuntimeException malformed) {
                log.warn("[remoteUnlock][request recovery payload parse failed][commandNo={}]", command.getCommandNo());
            }
        }
        return result;
    }

    /** 查看本次B0反馈。B1日志不带下发的A4序号，不可用B1推断本次操作成功。 */
    @Override
    public SelfRemoteLockStatus status(String commandNo) {
        return statusCore(commandNo, null, null, null, false);
    }

    /** C端只能查询自己已获授权房间内本次门锁命令，不能通过命令号枚举别的房间。 */
    public SelfRemoteLockStatus statusForInternal(String commandNo, Long storeId, Long roomId, Long lockDeviceId) {
        if (storeId == null || roomId == null || lockDeviceId == null)
            throw exception(REMOTE_UNLOCK_COMMAND_NOT_FOUND);
        return statusCore(commandNo, storeId, roomId, lockDeviceId, true);
    }

    /** C端高频轮询默认只读取本轮严格匹配的 A4/B0，不做无关 B1 模糊窗口查询。 */
    public SelfRemoteLockStatus statusForInternalByMac(String commandNo, Long storeId, Long roomId, String lockMac) {
        return statusForInternalByMac(commandNo, storeId, roomId, lockMac, false);
    }

    /**
     * 诊断工具可显式要求 B1 附近观测；即使看到 B1 也绝不能据此证明本轮 A4 成功。
     * 所有模式仍先按 storeId/roomId/lockMac 核对原始命令，严禁越权读其他门锁。
     */
    public SelfRemoteLockStatus statusForInternalByMac(String commandNo, Long storeId, Long roomId,
                                                        String lockMac, boolean includeNearbyB1) {
        if (storeId == null || roomId == null || lockMac == null
                || !lockMac.matches("(?i)[0-9A-F]{12}"))
            throw exception(REMOTE_UNLOCK_COMMAND_NOT_FOUND);
        return statusCore(commandNo, storeId, roomId, null, true,
                lockMac.toUpperCase(Locale.ROOT), includeNearbyB1);
    }

    @SuppressWarnings("unchecked")
    private SelfRemoteLockStatus statusCore(String commandNo, Long expectedStoreId, Long expectedRoomId,
            Long expectedLockDeviceId, boolean internal) {
        return statusCore(commandNo, expectedStoreId, expectedRoomId, expectedLockDeviceId, internal, null);
    }

    @SuppressWarnings("unchecked")
    private SelfRemoteLockStatus statusCore(String commandNo, Long expectedStoreId, Long expectedRoomId,
            Long expectedLockDeviceId, boolean internal, String expectedLockMac) {
        return statusCore(commandNo, expectedStoreId, expectedRoomId,
                expectedLockDeviceId, internal, expectedLockMac, true);
    }

    @SuppressWarnings("unchecked")
    private SelfRemoteLockStatus statusCore(String commandNo, Long expectedStoreId, Long expectedRoomId,
            Long expectedLockDeviceId, boolean internal, String expectedLockMac, boolean includeNearbyB1) {
        if (commandNo == null || commandNo.trim().isEmpty() || commandNo.length() > 128)
            throw exception(REMOTE_UNLOCK_COMMAND_NO_INVALID);
        SelfIotCommandDO command = commandMapper.selectByCommandNo(commandNo);
        if (command == null || !("remote_normal_unlock".equals(command.getAction())
                || "remote_emergency_unlock".equals(command.getAction())))
            throw exception(REMOTE_UNLOCK_COMMAND_NOT_FOUND);
        if (internal) {
            if (!Objects.equals(command.getStoreId(), expectedStoreId)
                    || !Objects.equals(command.getRoomId(), expectedRoomId)
                    || (expectedLockDeviceId != null
                        && !Objects.equals(command.getDeviceId(), expectedLockDeviceId))
                    || (expectedLockMac != null
                        && !expectedLockMac.equalsIgnoreCase(String.valueOf(command.getDeviceMac()))))
                throw exception(REMOTE_UNLOCK_COMMAND_NOT_FOUND);
        } else {
            requireStore(command.getStoreId());
        }
        SelfRemoteLockStatus status = new SelfRemoteLockStatus();
        status.setCommandNo(commandNo);
        status.setState("NO_MATCHED_B0_YET");
        status.setPhase("A4_SUBMITTED_WAITING_B0");
        status.setA4Submitted(true);
        status.setMessage("等待本轮A4指令的门锁B0回执；Broker接受不代表实际开门");
        Map<String, Object> req = JsonUtils.parseObject(command.getPayloadJson(), Map.class);
        Object metaValue = req == null ? null : req.get("businessMetadata");
        if (!(metaValue instanceof Map))
            return status;
        Map<String, Object> meta = (Map<String, Object>) metaValue;
        if (meta.get("clientRequestId") instanceof String)
            status.setRequestId((String) meta.get("clientRequestId"));
        status.setGatewayProtocolCommandId(command.getProtocolCommandId());
        Object validUntil = meta.get("validUntilUtcSeconds");
        if (validUntil instanceof Number)
            status.setValidUntilUtcSeconds(((Number) validUntil).longValue());
        Object seqObj = meta.get("bleSequence");
        if (seqObj == null)
            return status;
        long targetSeq;
        try {
            targetSeq = Long.parseLong(String.valueOf(seqObj));
        } catch (NumberFormatException ex) {
            return status;
        }
        status.setBleSequenceHex(String.format("%06X", targetSeq));
        // 快路径：CommandAckMatcher 已在持久化事务中严格校验门锁MAC/A4/序号/时间窗。
        // 不再每次状态轮询扫描最近200条C4日志。原始日志仍在 h_self_iot_device_event 中。
        if ((Integer.valueOf(2).equals(command.getStatus()) || Integer.valueOf(3).equals(command.getStatus()))
                && command.getResultCode() != null && command.getResultCode().startsWith("BLE_A4_")) {
            try {
                Map<String, Object> ackPayload = JsonUtils.parseObject(command.getResultJson(), Map.class);
                if (ackPayload != null && ackPayload.get("contentHex") instanceof String) {
                    BleLockReplyCodec.B0 b0 = BleLockReplyCodec.decodeB0(
                            (String) ackPayload.get("contentHex"), command.getDeviceMac());
                    if (b0 != null && b0.getInstruction() == 0xA4 && b0.getSequence() == targetSeq
                            && command.getResultCode()
                                    .equalsIgnoreCase(String.format("BLE_A4_%02X", b0.getResultCode()))) {
                        status.setDeviceResultCode(String.format("%02X", b0.getResultCode()));
                        status.setDeviceUtcSeconds(b0.getDeviceUtcSeconds());
                        Object receiveValue = ackPayload.get("receiveTime");
                        Long receiveSeconds = null;
                        if (receiveValue instanceof Number) {
                            receiveSeconds = ((Number) receiveValue).longValue() / 1000;
                        } else if (ackPayload.get("mqttReceivedAt") instanceof String) {
                            try {
                                receiveSeconds = Instant.parse((String) ackPayload.get("mqttReceivedAt"))
                                        .getEpochSecond();
                            } catch (RuntimeException ignored) {
                                /* historical data may lack a valid receive timestamp */ }
                        }
                        if (receiveSeconds != null) {
                            status.setReceiveUtcSeconds(receiveSeconds);
                            status.setDeviceClockSkewSeconds(b0.getDeviceUtcSeconds() - receiveSeconds);
                        }
                        status.setState(b0.getResultCode() == 1 ? "B0_EXECUTION_SUCCESS" : "B0_EXECUTION_FAILED");
                        status.setPhase("B0_MATCHED");
                        status.setConfirmationSource("B0_A4_SEQUENCE_MAC_MATCHED");
                        status.setExecutionConfirmed(true);
                        status.setTerminal(true);
                        status.setMessage(b0.getResultCode() == 1
                                ? "门锁B0报告执行成功；B1物理日志尚未与本次命令唯一关联"
                                : b0.getResultCode() == 0xE5 ? REMOTE_UNLOCK_DEVICE_TIME_EXPIRED.getMsg()
                                        : REMOTE_UNLOCK_DEVICE_REJECTED.getMsg());
                        if (b0.getResultCode() != 1)
                            status.setErrorCode(b0.getResultCode() == 0xE5
                                    ? REMOTE_UNLOCK_DEVICE_TIME_EXPIRED.getCode()
                                    : REMOTE_UNLOCK_DEVICE_REJECTED.getCode());
                        observeB1WhenRequested(status, command, includeNearbyB1);
                        log.info("[remoteUnlock][B0_E2E_STATUS][commandNo={}, state={}, sequence={}, deviceResultCode={}, b1Nearby={}, b1Correlation={}]",
                                commandNo, status.getState(), targetSeq, status.getDeviceResultCode(),
                                status.getNearbyB1Observed(), status.getB1CorrelationLevel());
                        return status;
                    }
                }
            } catch (RuntimeException malformed) {
                log.warn("[remoteUnlock][terminal B0 JSON invalid, fallback to event table][commandNo={}]", commandNo);
            }
        }
        // 非终态已由命令表明确判定，不做无意义的最近200条日志扫描。
        if ((Integer.valueOf(0).equals(command.getStatus()) || Integer.valueOf(1).equals(command.getStatus()))
                && (status.getValidUntilUtcSeconds() == null
                        || Instant.now().getEpochSecond() <= status.getValidUntilUtcSeconds() + 10)) {
            return status;
        }
        // 兼容历史旧命令：只检查网关、门锁、序号、接收时间都匹配的B0。
        if (command.getCreateTime() == null)
            return status;
        LocalDateTime since = command.getCreateTime().minusSeconds(1);
        List<SelfIotDeviceEventDO> events = eventMapper.selectList(new LambdaQueryWrapper<SelfIotDeviceEventDO>()
                .eq(SelfIotDeviceEventDO::getGatewayMac, command.getGatewayMac())
                .eq(SelfIotDeviceEventDO::getLogType, "C4")
                .eq(SelfIotDeviceEventDO::getLogSubType, "01")
                .ge(SelfIotDeviceEventDO::getReceiveTime, since)
                .le(SelfIotDeviceEventDO::getReceiveTime, command.getCreateTime().plusSeconds(120))
                .eq(SelfIotDeviceEventDO::getDeleted, false)
                .orderByDesc(SelfIotDeviceEventDO::getId).last("LIMIT 200"));
        for (SelfIotDeviceEventDO event : events) {
            // 其他命令已认领的日志禁止复用；事件时间必须在本次有效窗口附近。
            if (event.getMatchedCommandNo() != null
                    && !commandNo.equals(event.getMatchedCommandNo()))
                continue;
            if (event.getReceiveTime() != null && command.getExpireTime() != null
                    && event.getReceiveTime().isAfter(command.getExpireTime().plusSeconds(10)))
                continue;
            BleLockReplyCodec.B0 reply = BleLockReplyCodec.decodeB0(event.getContentHex(), command.getDeviceMac());
            if (reply == null || reply.getInstruction() != 0xA4 || reply.getSequence() != targetSeq)
                continue;
            status.setB0EventId(event.getId());
            status.setDeviceResultCode(String.format("%02X", reply.getResultCode()));
            status.setDeviceUtcSeconds(reply.getDeviceUtcSeconds());
            if (event.getReceiveTime() != null) {
                long receiveUtc = estimatedUtcAtReceive(event.getReceiveTime());
                status.setReceiveUtcSeconds(receiveUtc);
                status.setDeviceClockSkewSeconds(reply.getDeviceUtcSeconds() - receiveUtc);
            }
            status.setState(reply.getResultCode() == 1 ? "B0_EXECUTION_SUCCESS" : "B0_EXECUTION_FAILED");
            status.setPhase("B0_MATCHED");
            status.setConfirmationSource("B0_A4_SEQUENCE_MAC_MATCHED");
            status.setExecutionConfirmed(true);
            status.setTerminal(true);
            status.setMessage(reply.getResultCode() == 1
                    ? "门锁B0报告执行成功；B1物理日志尚未与本次命令唯一关联"
                    : reply.getResultCode() == 0xE5 ? REMOTE_UNLOCK_DEVICE_TIME_EXPIRED.getMsg()
                            : REMOTE_UNLOCK_DEVICE_REJECTED.getMsg());
            if (reply.getResultCode() != 1)
                status.setErrorCode(reply.getResultCode() == 0xE5
                        ? REMOTE_UNLOCK_DEVICE_TIME_EXPIRED.getCode()
                        : REMOTE_UNLOCK_DEVICE_REJECTED.getCode());
            observeB1WhenRequested(status, command, includeNearbyB1);
            log.info("[remoteUnlock][B0_E2E_STATUS_FALLBACK][commandNo={}, state={}, sequence={}, deviceResultCode={}, b1Nearby={}]",
                    commandNo, status.getState(), targetSeq, status.getDeviceResultCode(), status.getNearbyB1Observed());
            return status;
        }
        // 回执未知时，不能把超时当作门锁明确拒绝；防止触发客户端盲目重发。
        if (Integer.valueOf(4).equals(command.getStatus())
                || (status.getValidUntilUtcSeconds() != null
                        && Instant.now().getEpochSecond() > status.getValidUntilUtcSeconds() + 10)) {
            status.setState("RESULT_UNKNOWN");
            status.setPhase("A4_RESULT_UNKNOWN");
            status.setDeliveryUnknown(true);
            status.setMessage("开锁回执未确认（可能已执行），请核验门锁状态，勿自动重复开锁");
        } else if (Integer.valueOf(3).equals(command.getStatus())) {
            status.setState("DELIVERY_OR_DEVICE_FAILED");
            status.setPhase("A4_DELIVERY_OR_DEVICE_FAILED");
            status.setMessage("指令投递失败或设备拒绝，请检查命令结果和设备日志");
        }
        return status;
    }

    private void observeB1WhenRequested(SelfRemoteLockStatus status, SelfIotCommandDO command,
                                        boolean includeNearbyB1) {
        if (includeNearbyB1) {
            addNearbyB1Observation(status, command);
        } else {
            // null 表示「未执行辅助查询」，不是「确认附近没有 B1」。B0 仍是唯一成功依据。
            status.setNearbyB1Observed(null);
            status.setB1CorrelationLevel("NOT_QUERIED_FAST_PATH");
        }
    }

    /**
     * B1是独立的物理操作日志，不含A4指令序号。仅在B0已经被严格匹配后做一次轻量辅助查询。
     * 这里的 B1 表示同锁同网关在本次开锁附近出现了B1，无法唯一证明该B1属于本次A4。
     * 绝不能使用本结果从 NO_MATCHED_B0_YET 推进为 B0_EXECUTION_SUCCESS。
     */
    private void addNearbyB1Observation(SelfRemoteLockStatus status, SelfIotCommandDO command) {
        status.setNearbyB1Observed(false);
        status.setB1CorrelationLevel("NOT_CORRELATED_TO_A4");
        if (!"B0_EXECUTION_SUCCESS".equals(status.getState())
                || command.getCreateTime() == null || command.getGatewayMac() == null
                || command.getDeviceMac() == null) return;
        String lockMac = command.getDeviceMac().replace(":", "").replace("-", "").toUpperCase(Locale.ROOT);
        if (!lockMac.matches("[0-9A-F]{12}")) return;
        try {
            LocalDateTime from = command.getSendTime() == null
                    ? command.getCreateTime() : command.getSendTime();
            // 限制30秒窗口且只取第一条；不扫描历史和其它锁的B1日志。
            List<SelfIotDeviceEventDO> candidates = eventMapper.selectList(
                    new LambdaQueryWrapper<SelfIotDeviceEventDO>()
                            .eq(SelfIotDeviceEventDO::getGatewayMac, command.getGatewayMac())
                            .eq(SelfIotDeviceEventDO::getLogType, "C4")
                            .eq(SelfIotDeviceEventDO::getLogSubType, "01")
                            .ge(SelfIotDeviceEventDO::getReceiveTime, from)
                            .le(SelfIotDeviceEventDO::getReceiveTime, from.plusSeconds(30))
                            .likeRight(SelfIotDeviceEventDO::getContentHex, lockMac + "B1")
                            .eq(SelfIotDeviceEventDO::getDeleted, false)
                            .orderByAsc(SelfIotDeviceEventDO::getId).last("LIMIT 1"));
            if (candidates.isEmpty()) return;
            SelfIotDeviceEventDO b1 = candidates.get(0);
            // 6B MAC + 20B B1必须严格满足长度和报文前缀。
            if (b1.getContentHex() == null || b1.getContentHex().length() != 52
                    || !b1.getContentHex().regionMatches(true, 0, lockMac + "B1", 0, 14)) return;
            status.setNearbyB1Observed(true);
            status.setNearbyB1EventId(b1.getId());
            if (b1.getReceiveTime() != null)
                status.setNearbyB1ReceiveUtcSeconds(estimatedUtcAtReceive(b1.getReceiveTime()));
            status.setB1CorrelationLevel("SAME_LOCK_GATEWAY_TIME_WINDOW_ONLY");
        } catch (RuntimeException ex) {
            // B1辅助证据查询故障不应阻断已经严格匹配的B0成功。
            log.warn("[remoteUnlock][B1 auxiliary observation unavailable][commandNo={}]", command.getCommandNo(), ex);
        }
    }

    private void requireStore(Long storeId) {
        if (storeId == null || storeId <= 0)
            throw exception(REMOTE_UNLOCK_STORE_ID_INVALID);
        // 永远保持真实后端鉴权：前端切店取消请求只是优化体验，不是安全边界。
        if (!scope.hasStorePermission(storeId)) {
            log.warn("[remoteUnlock][store permission denied] userId={}, requestStoreId={}, headerStoreId={}",
                    SecurityFrameworkUtils.getLoginUserId(), storeId, StoreRequestUtils.getRequestStoreId());
            throw exception(REMOTE_UNLOCK_STORE_FORBIDDEN);
        }
    }
}
