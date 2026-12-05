package com.nexloko.lkl.module.hotel.controller.admin.iot;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.tenant.core.aop.TenantIgnore;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfRemoteLockMapper;
import com.nexloko.lkl.module.hotel.controller.admin.internal.LocalProfileApiBridgeAccess;
import com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockServiceImpl;
import com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import javax.servlet.http.HttpServletRequest;

import javax.annotation.Resource;
import javax.annotation.security.PermitAll;
import javax.validation.Valid;
import javax.validation.constraints.NotNull;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.time.Duration;
import org.springframework.data.redis.core.StringRedisTemplate;
import java.util.LinkedHashMap;
import java.util.Objects;
import static com.nexloko.lkl.module.hotel.enums.SelfRemoteUnlockErrorCodeConstants.*;

/**
 * profileapi 内部接口。
 * dev/test/prod 统一使用 127.0.0.1:48080 免 Token 的同机桥接入口。
 * 非本机 HTTP 请求拒绝，业务与设备在线校验保持不变。
 */
@Tag(name = "内部接口 - C端自有网关远程开锁")
@Slf4j
@RestController
@PermitAll
@TenantIgnore
@RequestMapping("/internal/self-iot/remote-lock")
public class SelfInternalRemoteLockController {

    @Resource private SelfRemoteLockServiceImpl service;
    @Resource private SelfRemoteLockMapper mapper;
    @Resource private StringRedisTemplate redis;
    @Value("${lkl.internal.loopback-port:48080}") private int loopbackPort;
    /** 超过此时间仍只有 PROCESSING 时返回结果不确定，绝不猜测 A4 未投递。 */
    @Value("${lkl.self-iot.remote-unlock.request-lookup-pending-max-ms:20000}")
    private long requestLookupPendingMaxMs;

    /** 最小化联通性探针：本机直连，无数据库查询，不会下发任何设备指令。 */
    @PostMapping("/ping")
    @Operation(summary = "内部网关桥接本机路由检查（不触发开锁）")
    public CommonResult<Map<String, Object>> ping(
            HttpServletRequest request) {
        if (!isLocalBridgeRequest(request)) {
            log.warn("【C端自有网关桥接】ping 非本机请求已拒绝，localPort={}, remoteAddr={}",
                    request.getLocalPort(), request.getRemoteAddr());
            return CommonResult.error(REMOTE_UNLOCK_INTERNAL_UNAUTHORIZED.getCode(),
                    REMOTE_UNLOCK_INTERNAL_UNAUTHORIZED.getMsg());
        }
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("bridgeReady", true);
        state.put("service", "SELF_GATEWAY_REMOTE_LOCK");
        return CommonResult.success(state);
    }

    @PostMapping("/availability")
    @Operation(summary = "C端门锁在线预检（不下发）")
    public CommonResult<Map<String, Object>> availability(
            @Valid @RequestBody RemoteLockReq req,
            HttpServletRequest request) {
        if (!isLocalBridgeRequest(request)) return CommonResult.error(REMOTE_UNLOCK_INTERNAL_UNAUTHORIZED.getCode(), REMOTE_UNLOCK_INTERNAL_UNAUTHORIZED.getMsg());
        return CommonResult.success(resolve(req));
    }

    @PostMapping("/open")
    @Operation(summary = "C端门锁普通开锁，禁止应急开锁")
    public CommonResult<Object> open(@Valid @RequestBody RemoteLockReq req,
                                      HttpServletRequest request) {
        final long openStartNanos = System.nanoTime();
        if (!isLocalBridgeRequest(request)) return CommonResult.error(REMOTE_UNLOCK_INTERNAL_UNAUTHORIZED.getCode(), REMOTE_UNLOCK_INTERNAL_UNAUTHORIZED.getMsg());
        // 快速提交：只在这里做受信拓扑 MAC->设备ID 的唯一映射；绝不采信前端 lockDeviceId。
        // 完整在线/心跳/授权检查由 unlockCore 紧贴 MQTT 下发前执行，避免这里
        // resolve() -> readyRoomDevices() 和 unlockCore() 重复进行同一轮数据库/在线查询。
        Long lockDeviceId = resolveTargetLockDeviceId(req);
        if (lockDeviceId == null)
            return CommonResult.error(REMOTE_UNLOCK_LOCK_UNAVAILABLE.getCode(), REMOTE_UNLOCK_LOCK_UNAVAILABLE.getMsg());
        final long topologyMs = java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - openStartNanos);
        // 同一用户点击网络重试/HTTP重试只能形成一次A4，Redis不可用时不冒险开锁。
        String requestId = req.getRequestId() == null ? "" : req.getRequestId().trim();
        if (!requestId.matches("[A-Za-z0-9_-]{8,100}"))
            return CommonResult.error(REMOTE_UNLOCK_REQUEST_ID_INVALID.getCode(), REMOTE_UNLOCK_REQUEST_ID_INVALID.getMsg());
        String idempotencyKey = "lkl:remote:c:self:" + req.getStoreId() + ":" + req.getRoomId()
                + ":" + lockDeviceId + ":" + requestId;
        try {
            if (!Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(idempotencyKey,
                    "PROCESSING", Duration.ofMinutes(3))))
                return CommonResult.error(REMOTE_UNLOCK_REQUEST_DUPLICATE.getCode(), REMOTE_UNLOCK_REQUEST_DUPLICATE.getMsg());
        } catch (RuntimeException ex) {
            log.error("【C端自有开锁】幂等存储异常，拒绝下发", ex);
            return CommonResult.error(REMOTE_UNLOCK_INTERNAL_UNAVAILABLE.getCode(), REMOTE_UNLOCK_INTERNAL_UNAVAILABLE.getMsg());
        }
        // 用请求编号建立可恢复的查询索引。HTTP 超时后小程序通过 /status + requestId
        // 找回本轮 commandNo，绝不把“没收到 HTTP 响应”当作未下发。
        String lookupKey = requestLookupKey(req.getStoreId(), req.getRoomId(), req.getDeviceMac(), requestId);
        try {
            if (!Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(
                    lookupKey, "PROCESSING:" + System.currentTimeMillis(), Duration.ofMinutes(10)))) {
                return CommonResult.error(REMOTE_UNLOCK_REQUEST_DUPLICATE.getCode(), REMOTE_UNLOCK_REQUEST_DUPLICATE.getMsg());
            }
        } catch (RuntimeException ex) {
            log.error("【C端自有开锁】请求状态索引不可用；本次不下发", ex);
            return CommonResult.error(REMOTE_UNLOCK_INTERNAL_UNAVAILABLE.getCode(), REMOTE_UNLOCK_INTERNAL_UNAVAILABLE.getMsg());
        }
        final long idempotencyMs = java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - openStartNanos);
        // unlockCore 内部在提交 A0/A4 前再次查询物理拓扑、MQTT会话及 BLE 在线。
        // 即使内部请求超时/抛异常，也保留幂等键直到过期，以防指令已发出而再次重复A4。
        com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockSubmitResp submitted;
        try {
            submitted = service.unlockForInternal(req.getStoreId(), req.getRoomId(), lockDeviceId, requestId);
        } catch (ServiceException ex) {
            // 仅 A0 已确认失败的场景能证明 A4 尚未构造或下发，允许手机 BLE 安全自动回退。
            // MQTT QoS1 PUBACK 并非门锁执行回包；A0 超时本身也不等于网关已离线。
            if (isDefinitePreA4ClockFailure(ex.getCode())) {
                writeLookupResult(lookupKey, "PRE_A4_FAILED:" + ex.getCode());
                log.warn("[remoteUnlock][PRE_A4_TERMINAL][storeId={}, roomId={}, requestId={}, errorCode={}, a4Submitted=false, safeToAutoBle=true]",
                        req.getStoreId(), req.getRoomId(), requestId, ex.getCode());
                return CommonResult.success(buildPreA4Failure(requestId, ex.getCode()));
            }
            // 异常可能发生在命令保存或发布之后；禁止据此推断 A4 未投递。
            writeLookupResult(lookupKey, "SUBMISSION_UNKNOWN");
            throw ex;
        } catch (RuntimeException ex) {
            writeLookupResult(lookupKey, "SUBMISSION_UNKNOWN");
            throw ex;
        }
        // 响应设备ID来自当前服务端唯一拓扑，不信任客户端传入值。
        submitted.setLockDeviceId(lockDeviceId);
        try {
            redis.opsForValue().set(lookupKey, "COMMAND:" + submitted.getCommandNo(), Duration.ofMinutes(10));
        } catch (RuntimeException ex) {
            // 此时 A4 可能已投递，严禁重试开锁。客户端仍可按已收到的 commandNo 查询。
            log.error("【C端自有开锁】A4已提交但请求索引保存失败，commandNo={}", submitted.getCommandNo(), ex);
        }
        log.info("[remoteUnlock][ADMIN_STAGE_LATENCY][requestId={}, storeId={}, roomId={}, topologyMs={}, idempotencyMs={}, totalMs={}, commandNo={}]",
                requestId, req.getStoreId(), req.getRoomId(), topologyMs, idempotencyMs,
                java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - openStartNanos),
                submitted.getCommandNo());
        return CommonResult.success(submitted);
    }

    @PostMapping("/status")
    @Operation(summary = "C端门锁本轮B0执行状态查询")
    public CommonResult<Object> status(@Valid @RequestBody RemoteLockReq req,
                                        HttpServletRequest request) {
        if (!isLocalBridgeRequest(request)) return CommonResult.error(REMOTE_UNLOCK_INTERNAL_UNAUTHORIZED.getCode(), REMOTE_UNLOCK_INTERNAL_UNAUTHORIZED.getMsg());
        String mac = normalizeMac(req.getDeviceMac());
        if (req.getStoreId() == null || req.getRoomId() == null || mac == null)
            return CommonResult.error(REMOTE_UNLOCK_COMMAND_NO_INVALID.getCode(), REMOTE_UNLOCK_COMMAND_NO_INVALID.getMsg());
        String commandNo = req.getCommandNo() == null ? "" : req.getCommandNo().trim();
        if (commandNo.isEmpty()) {
            String requestId = req.getRequestId() == null ? "" : req.getRequestId().trim();
            if (!requestId.matches("[A-Za-z0-9_-]{8,100}"))
                return CommonResult.error(REMOTE_UNLOCK_REQUEST_ID_INVALID.getCode(), REMOTE_UNLOCK_REQUEST_ID_INVALID.getMsg());
            String value = null;
            try {
                value = redis.opsForValue().get(requestLookupKey(req.getStoreId(), req.getRoomId(), mac, requestId));
            } catch (RuntimeException ex) {
                // Redis 暂时不可达时仍允许只读查询 DB 中已经持久化的命令；不允许重发 A4。
                log.warn("【C端开锁结果】Redis索引查询失败，尝试只读数据库恢复", ex);
            }
            // Redis 仅负责快速定位；即使 Redis 重启或 HTTP 刚好在写回索引前断开，
            // 仍可根据 h_self_iot_command.payload_json 的原始 requestId 恢复本轮命令。
            if (value == null || !value.startsWith("COMMAND:")) {
                String recovered = service.findInternalCommandNoByRequestId(
                        req.getStoreId(), req.getRoomId(), mac, requestId);
                if (recovered != null) {
                    value = "COMMAND:" + recovered;
                    try {
                        redis.opsForValue().set(requestLookupKey(req.getStoreId(), req.getRoomId(), mac, requestId),
                                value, Duration.ofMinutes(10));
                    } catch (RuntimeException ignored) {
                        // DB 已确认命令，无须依赖 Redis 才能返回结果。
                    }
                }
            }
            if (value == null) {
                return CommonResult.error(REMOTE_UNLOCK_COMMAND_NOT_FOUND.getCode(), REMOTE_UNLOCK_COMMAND_NOT_FOUND.getMsg());
            }
            if (value.startsWith("PRE_A4_FAILED:")) {
                Integer code = null;
                try { code = Integer.valueOf(value.substring("PRE_A4_FAILED:".length())); }
                catch (NumberFormatException ignored) { /* 不信任异常的Redis格式 */ }
                if (code != null && isDefinitePreA4ClockFailure(code)) {
                    return CommonResult.success(buildPreA4Failure(requestId, code));
                }
                // 记录格式不完整时禁止推测A4状态。
                value = "SUBMISSION_UNKNOWN";
            }
            if (!value.startsWith("COMMAND:")) {
                com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockStatus pending =
                        new com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockStatus();
                pending.setRequestId(requestId);
                pending.setA4Submitted(null);
                pending.setSafeToAutoBle(false);
                pending.setDeliveryUnknown(true);
                boolean stale = "SUBMISSION_UNKNOWN".equals(value);
                if (value.startsWith("PROCESSING:")) {
                    try {
                        long startedAt = Long.parseLong(value.substring("PROCESSING:".length()));
                        stale = startedAt > 0 && System.currentTimeMillis() - startedAt
                                >= Math.max(10000L, requestLookupPendingMaxMs);
                    } catch (NumberFormatException ignored) { stale = true; }
                }
                pending.setState(stale ? "RESULT_UNKNOWN" : "SUBMISSION_PENDING");
                pending.setPhase(stale ? "SUBMISSION_UNCERTAIN" : "SUBMISSION_PENDING");
                pending.setTerminal(stale);
                pending.setMessage(stale ? "本次请求的A4提交结果未知，请勿自动重复开锁"
                        : "正在确认本次请求是否已生成A4；不能重复提交开锁");
                return CommonResult.success(pending);
            }
            commandNo = value.substring("COMMAND:".length());
        }
        // 不经过 /availability，当前 MQTT/BLE 状态变化不影响历史 B0 查询。
        // service 还会严格比对原始命令的 storeId/roomId/deviceMac。
        com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockStatus state =
                service.statusForInternalByMac(commandNo, req.getStoreId(), req.getRoomId(), mac);
        if (state.isTerminal()) {
            log.info("[remoteUnlock][INTERNAL_STATUS][storeId={}, roomId={}, requestId={}, commandNo={}, state={}, executionConfirmed={}, resultCode={}, b1Nearby={}]",
                    req.getStoreId(), req.getRoomId(), state.getRequestId(), state.getCommandNo(), state.getState(),
                    state.isExecutionConfirmed(), state.getDeviceResultCode(), state.getNearbyB1Observed());
        } else {
            log.debug("[remoteUnlock][INTERNAL_STATUS_PENDING][commandNo={}, state={}]", commandNo, state.getState());
        }
        return CommonResult.success(state);
    }

    private boolean isDefinitePreA4ClockFailure(Integer errorCode) {
        return errorCode != null && (errorCode.equals(REMOTE_UNLOCK_CLOCK_SYNC_TIMEOUT.getCode())
                || errorCode.equals(REMOTE_UNLOCK_CLOCK_SYNC_FAILED.getCode())
                || errorCode.equals(REMOTE_UNLOCK_CLOCK_DRIFT.getCode()));
    }

    private void writeLookupResult(String lookupKey, String value) {
        try {
            redis.opsForValue().set(lookupKey, value, Duration.ofMinutes(10));
        } catch (RuntimeException ex) {
            // 已失败的请求绝不重发；Redis 故障仍让 /open 返回已知的 A0 失败终态。
            log.error("[remoteUnlock][LOOKUP_STATE_WRITE_FAILED][state={}]", value, ex);
        }
    }

    private com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockStatus buildPreA4Failure(
            String requestId, int errorCode) {
        com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockStatus state =
                new com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockStatus();
        state.setRequestId(requestId);
        state.setState(errorCode == REMOTE_UNLOCK_CLOCK_SYNC_TIMEOUT.getCode()
                ? "A0_B0_TIMEOUT" : "PRE_A4_FAILED");
        state.setPhase("PRE_A4_FAILED");
        state.setA4Submitted(false);
        state.setSafeToAutoBle(true);
        state.setExecutionConfirmed(false);
        state.setDeliveryUnknown(false);
        state.setTerminal(true);
        state.setErrorCode(errorCode);
        state.setMessage(errorCode == REMOTE_UNLOCK_CLOCK_SYNC_TIMEOUT.getCode()
                ? REMOTE_UNLOCK_CLOCK_SYNC_TIMEOUT.getMsg()
                : errorCode == REMOTE_UNLOCK_CLOCK_DRIFT.getCode()
                    ? REMOTE_UNLOCK_CLOCK_DRIFT.getMsg()
                    : REMOTE_UNLOCK_CLOCK_SYNC_FAILED.getMsg());
        return state;
    }

    private String requestLookupKey(Long storeId, Long roomId, String deviceMac, String requestId) {
        // 完整 MAC + 有效请求编号 + 门店/房间隔离；不保存手机号、密码或蓝牙密钥。
        return "lkl:remote:c:self:lookup:" + storeId + ":" + roomId + ":"
                + normalizeMac(deviceMac) + ":" + requestId;
    }

    /** 只定位自有门锁，不证明在线；真实在线/物理绑定仍在 unlockCore 最终核验。 */
    private Long resolveTargetLockDeviceId(RemoteLockReq req) {
        if (req.getStoreId() == null || req.getStoreId() <= 0
                || req.getRoomId() == null || req.getRoomId() <= 0) return null;
        String lockMac = normalizeMac(req.getDeviceMac());
        if (lockMac == null) return null;
        Long found = null;
        int matches = 0;
        for (SelfRemoteLockView row : mapper.selectRoomCandidates(req.getStoreId(), req.getRoomId())) {
            if (!lockMac.equals(normalizeMac(row.getLockMac()))) continue;
            if (++matches > 1 || row.getLockDeviceId() == null) return null;
            found = row.getLockDeviceId();
        }
        return matches == 1 ? found : null;
    }

    private Map<String, Object> resolve(RemoteLockReq req) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("channel", "SELF_GATEWAY_BLE");
        result.put("supported", false);
        result.put("available", false);
        result.put("gatewayOnline", false);
        result.put("lockOnline", false);
        result.put("message", "当前门锁无有效自有网关绑定或设备离线");
        String lockMac = normalizeMac(req.getDeviceMac());
        if (req.getStoreId() == null || req.getStoreId() <= 0 || req.getRoomId() == null
                || req.getRoomId() <= 0 || lockMac == null) return result;
        // 原始拓扑仅用于认定供应商归属，不作为在线依据。
        List<SelfRemoteLockView> candidates = mapper.selectRoomCandidates(req.getStoreId(), req.getRoomId());
        int matches = 0;
        for (SelfRemoteLockView candidate : candidates) {
            if (!lockMac.equals(normalizeMac(candidate.getLockMac()))) continue;
            matches++;
            result.put("supported", true);
            result.put("gatewayMac", candidate.getGatewayMac());
            if (candidate.getLockLastSeenTime() != null)
                result.put("capabilitySyncTime", candidate.getLockLastSeenTime()
                        .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli());
            result.put("lockDeviceId", candidate.getLockDeviceId());
        }
        if (matches != 1) {
            if (matches > 1) result.put("message", "当前门锁存在重复物理拓扑，请联系管理员修复");
            return result;
        }
        // readyRoomDevices 采用真实 MQTT 会话 + 有效 BLE 心跳，任一异常一律不返回候选。
        for (SelfRemoteLockView ready : service.listRoomDevicesForInternal(req.getStoreId(), req.getRoomId())) {
            if (!lockMac.equals(normalizeMac(ready.getLockMac()))) continue;
            if (!Objects.equals(result.get("lockDeviceId"), ready.getLockDeviceId())) continue;
            result.put("gatewayOnline", true);
            result.put("lockOnline", true);
            result.put("available", ready.isReady() && ready.isUnlockEnabled());
            result.put("message", ready.isUnlockEnabled() ? "" : ready.getUnlockDisabledReason());
            break;
        }
        return result;
    }

    private String normalizeMac(String value) {
        if (value == null) return null;
        String mac = value.replace(":", "").replace("-", "").replace(" ", "")
                .toUpperCase(Locale.ROOT);
        return mac.matches("[0-9A-F]{12}") ? mac : null;
    }

    private boolean isLocalBridgeRequest(HttpServletRequest request) {
        return LocalProfileApiBridgeAccess.isLocal(request, loopbackPort);
    }

    @Data
    public static class RemoteLockReq {
        @NotNull private Long storeId;
        @NotNull private Long roomId;
        private Long orderId;
        private String phone;
        private String deviceMac;
        private Long lockDeviceId;
        private String commandNo;
        private String requestId;
        private String source;
    }
}
