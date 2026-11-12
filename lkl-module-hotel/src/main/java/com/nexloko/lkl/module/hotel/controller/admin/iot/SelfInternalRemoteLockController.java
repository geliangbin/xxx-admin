package com.nexloko.lkl.module.hotel.controller.admin.iot;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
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
        if (!isLocalBridgeRequest(request)) return CommonResult.error(REMOTE_UNLOCK_INTERNAL_UNAUTHORIZED.getCode(), REMOTE_UNLOCK_INTERNAL_UNAUTHORIZED.getMsg());
        // 校验实体锁、房间、网关实时在线与门锁BLE心跳；不接受浏览器提供的网关地址。
        Map<String, Object> available = resolve(req);
        if (!Boolean.TRUE.equals(available.get("available")))
            return CommonResult.error(REMOTE_UNLOCK_LOCK_UNAVAILABLE.getCode(), String.valueOf(available.get("message")));
        Long lockDeviceId = (Long) available.get("lockDeviceId");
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
                    lookupKey, "PROCESSING", Duration.ofMinutes(10)))) {
                return CommonResult.error(REMOTE_UNLOCK_REQUEST_DUPLICATE.getCode(), REMOTE_UNLOCK_REQUEST_DUPLICATE.getMsg());
            }
        } catch (RuntimeException ex) {
            log.error("【C端自有开锁】请求状态索引不可用；本次不下发", ex);
            return CommonResult.error(REMOTE_UNLOCK_INTERNAL_UNAVAILABLE.getCode(), REMOTE_UNLOCK_INTERNAL_UNAVAILABLE.getMsg());
        }
        // unlockCore 内部在提交 A0/A4 前再次查询物理拓扑、MQTT会话及 BLE 在线。
        // 即使内部请求超时/抛异常，也保留幂等键直到过期，以防指令已发出而再次重复A4。
        com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockSubmitResp submitted =
                service.unlockForInternal(req.getStoreId(), req.getRoomId(), lockDeviceId, requestId);
        try {
            redis.opsForValue().set(lookupKey, "COMMAND:" + submitted.getCommandNo(), Duration.ofMinutes(10));
        } catch (RuntimeException ex) {
            // 此时 A4 可能已投递，严禁重试开锁。客户端仍可按已收到的 commandNo 查询。
            log.error("【C端自有开锁】A4已提交但请求索引保存失败，commandNo={}", submitted.getCommandNo(), ex);
        }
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
            if (!value.startsWith("COMMAND:")) {
                com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockStatus pending =
                        new com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockStatus();
                pending.setState("SUBMISSION_PENDING");
                pending.setPhase("SUBMISSION_PENDING");
                pending.setMessage("正在确认本次请求是否已生成A4；不能重复提交开锁");
                pending.setDeliveryUnknown(true);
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

    private String requestLookupKey(Long storeId, Long roomId, String deviceMac, String requestId) {
        // 完整 MAC + 有效请求编号 + 门店/房间隔离；不保存手机号、密码或蓝牙密钥。
        return "lkl:remote:c:self:lookup:" + storeId + ":" + roomId + ":"
                + normalizeMac(deviceMac) + ":" + requestId;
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
