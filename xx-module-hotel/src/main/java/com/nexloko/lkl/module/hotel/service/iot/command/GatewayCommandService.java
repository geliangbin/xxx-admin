package com.nexloko.lkl.module.hotel.service.iot.command;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.service.selfiot.impl.SelfIotGatewayDispatchProperties;
import com.nexloko.lkl.module.hotel.service.iot.gatewaylog.GatewayAuditContextResolver;
import com.nexloko.lkl.module.hotel.service.selfiot.protocol.LklGatewayBleProtocol;
import org.springframework.stereotype.Service;
import lombok.extern.slf4j.Slf4j;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 网关设备统一控制 Service。
 *
 * <p>所有真实下行（MQTT调试、正式业务控制、绑定/解绑、配置、OTA）都应先进入本服务，
 * 再统一进入 {@link SelfIotCommandRecordService}，最终由同一个 Dispatcher 投递。</p>
 *
 * <p>本服务负责：</p>
 * <ul>
 *     <li>统一分配/校验4B protocolCommandId；</li>
 *     <li>统一构造0x50动态协议帧；</li>
 *     <li>MQTT通道下对业务 action 做无网络I/O的协议预校验；</li>
 *     <li>统一构造 h_self_iot_command 并交给命令记录服务持久化、投递。</li>
 * </ul>
 *
 * <p>本服务不负责门店权限、设备拓扑、在线状态等业务规则，这些规则仍由上层业务 Service 校验。</p>
 */
@Slf4j
@Service
public class GatewayCommandService {

    private final GatewayCommandIdGenerator commandIdGenerator;
    private final SelfIotCommandRecordService commandRecordService;
    private final SelfIotGatewayDispatchProperties dispatchProperties;

    public GatewayCommandService(GatewayCommandIdGenerator commandIdGenerator,
                                 SelfIotCommandRecordService commandRecordService,
                                 SelfIotGatewayDispatchProperties dispatchProperties) {
        this.commandIdGenerator = commandIdGenerator;
        this.commandRecordService = commandRecordService;
        this.dispatchProperties = dispatchProperties;
    }

    /** 提交业务 action 命令。 */
    public SelfIotCommandDO submit(GatewayCommandRequest request) {
        requireRequest(request);
        String gatewayMac = normalizeMac(request.getGatewayMac());
        long protocolCommandId = resolveProtocolCommandId(
                gatewayMac, request.getPayload(), request.getRequestedProtocolCommandId());
        preflightBusinessProtocol(request, gatewayMac, protocolCommandId);
        return persist(request, gatewayMac, protocolCommandId, request.getPayload());
    }

    /**
     * 提交显式协议命令。Debug动态指令与正式业务的明确F0/F1/F2/F3指令共用此入口。
     */
    public GatewayDynamicCommandResult submitDynamic(GatewayDynamicCommandRequest request) {
        final long stageStartedNanos = System.nanoTime();
        requireRequest(request);
        String gatewayMac = normalizeMac(request.getGatewayMac());

        LklGatewayMqttFrame frame;
        byte[] frameBytes;
        long protocolCommandId;
        boolean utcGeneratedByServer = false;
        if (StrUtil.isNotBlank(request.getPayloadHex())) {
            frameBytes = LklHexUtils.fromHex(request.getPayloadHex());
            frame = LklGatewayMqttFrameCodec.parseDownlink(frameBytes);
            validateRuntimeDerivedRawFrame(frame);
            if (!Objects.equals(gatewayMac, frame.getGatewayMac())) {
                throw exception(HOTEL_GATEWAY_COMMAND_255, gatewayMac, frame.getGatewayMac());
            }
            Long requested = request.getCommandId() != null
                    ? request.getCommandId() : request.getRequestedProtocolCommandId();
            if (requested != null && !Objects.equals(requested, frame.getCommandId())) {
                throw exception(HOTEL_GATEWAY_COMMAND_256, requested, frame.getCommandId());
            }
            protocolCommandId = frame.getCommandId();
            commandIdGenerator.assertAvailable(gatewayMac, protocolCommandId);
        } else {
            if (StrUtil.isBlank(request.getCmdTypeHex()) || StrUtil.isBlank(request.getCmdSubTypeHex())) {
                throw exception(HOTEL_GATEWAY_COMMAND_257);
            }
            utcGeneratedByServer = isUtcSyncCommand(request.getCmdTypeHex(), request.getCmdSubTypeHex());
            normalizeRuntimeDerivedContent(request);
            if (StrUtil.isNotBlank(request.getContentHex()) && request.getContentText() != null) {
                throw exception(HOTEL_GATEWAY_COMMAND_258);
            }
            Long requested = request.getCommandId() != null
                    ? request.getCommandId() : request.getRequestedProtocolCommandId();
            if (requested == null) {
                protocolCommandId = commandIdGenerator.next(gatewayMac);
            } else {
                commandIdGenerator.assertAvailable(gatewayMac, requested);
                protocolCommandId = requested;
            }
            byte[] content = StrUtil.isNotBlank(request.getContentHex())
                    ? LklHexUtils.fromHex(request.getContentHex())
                    : request.getContentText() == null
                    ? new byte[0]
                    : request.getContentText().getBytes(StandardCharsets.UTF_8);
            frameBytes = LklGatewayMqttFrameCodec.buildDownlinkHex(
                    gatewayMac, protocolCommandId, request.getCmdTypeHex(), request.getCmdSubTypeHex(),
                    LklHexUtils.toHex(content));
            frame = LklGatewayMqttFrameCodec.parseDownlink(frameBytes);
        }

        if (frame.getCommandType() == 0xF3 && frame.getCommandSubType() == 0x01) {
            LklGatewayBleProtocol.validateBlePassthroughContent(frame.getContent());
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("cmdType", frame.getCommandTypeHex());
        payload.put("cmdSubType", frame.getCommandSubTypeHex());
        payload.put("contentHex", frame.getContentHex());
        payload.put("contentLength", frame.getContentLength());
        payload.put("commandId", frame.getCommandId());
        payload.put("commandIdHex", frame.getCommandIdHex());
        payload.put("downlinkTrailerPresent", false);
        payload.put("frameHex", LklHexUtils.toHex(frameBytes));
        if (isUtcSyncCommand(frame.getCommandType(), frame.getCommandSubType())) {
            long wireSeconds = unsignedInt32(frame.getContent());
            long utcSeconds = GatewayChinaTimeSync.toUtcSeconds(wireSeconds);
            payload.put("utcGeneratedByServer", utcGeneratedByServer);
            payload.put("utcServerValidated", true);
            payload.put("timeEncoding", "CHINA_UTC_PLUS_8");
            payload.put("wireSeconds", wireSeconds);
            payload.put("wireHex", frame.getContentHex());
            payload.put("chinaTime", GatewayChinaTimeSync.formatChinaTime(wireSeconds));
            // UTC 字段始终是真实 Unix epoch，避免日志与其它业务重复 +8 小时。
            payload.put("utcSeconds", utcSeconds);
            payload.put("utcTime", Instant.ofEpochSecond(utcSeconds).toString());
        }
        if (CommandAckPolicyResolver.SOURCE_DEBUG.equalsIgnoreCase(request.getSourceType())) {
            payload.put("debug", true);
        }
        if (request.getBusinessMetadata() != null && !request.getBusinessMetadata().isEmpty()) {
            // 只做审计/上下文持久化，不参与 0x50 帧编码。
            payload.put("businessMetadata", new LinkedHashMap<>(request.getBusinessMetadata()));
        }

        SelfIotCommandDO command = buildCommand(request, gatewayMac, protocolCommandId, payload);
        final long frameReadyMs = java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(
                System.nanoTime() - stageStartedNanos);
        SelfIotCommandDO persisted = commandRecordService.createAndDispatch(command);
        if ("remote_unlock_sync_clock".equals(command.getAction())
                || "remote_normal_unlock".equals(command.getAction())
                || "remote_emergency_unlock".equals(command.getAction())) {
            final long totalMs = java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(
                    System.nanoTime() - stageStartedNanos);
            log.info("[remoteUnlock][COMMAND_BUILD_DISPATCH_LATENCY][commandNo={}, action={}, "
                            + "frameBuildMs={}, outboxAndDispatchMs={}, totalMs={}]",
                    command.getCommandNo(), command.getAction(), frameReadyMs,
                    totalMs - frameReadyMs, totalMs);
        }
        return new GatewayDynamicCommandResult(command, persisted, frame);
    }

    /**
     * 运行时派生协议字段统一在服务端最终生成。
     *
     * <p>F1/0A 的 content=4B「真实 UTC 秒 + 28800」。结构化调用的客户端传入值
     * 不作为可信时间源；手动完整 payloadHex 则必须符合新的固件兼容编码和时效校验。</p>
     */
    private void validateRuntimeDerivedRawFrame(LklGatewayMqttFrame frame) {
        if (frame == null || !isUtcSyncCommand(frame.getCommandType(), frame.getCommandSubType())) return;
        if (frame.getContent() == null || frame.getContent().length != 4) {
            throw exception(HOTEL_GATEWAY_COMMAND_259);
        }
        long wireSeconds = unsignedInt32(frame.getContent());
        long nowUtcSeconds = Instant.now().getEpochSecond();
        long skewSeconds = Math.abs(nowUtcSeconds - GatewayChinaTimeSync.toUtcSeconds(wireSeconds));
        if (skewSeconds > 5L) {
            throw exception(HOTEL_GATEWAY_COMMAND_260, skewSeconds);
        }
    }

    private void normalizeRuntimeDerivedContent(GatewayDynamicCommandRequest request) {
        if (!isUtcSyncCommand(request.getCmdTypeHex(), request.getCmdSubTypeHex())) {
            return;
        }
        long wireSeconds = GatewayChinaTimeSync.toWireSeconds(Instant.now().getEpochSecond());
        request.setContentText(null);
        request.setContentHex(String.format("%08X", wireSeconds));
    }

    private boolean isUtcSyncCommand(String typeHex, String subTypeHex) {
        return parseHexByte(typeHex) == 0xF1 && parseHexByte(subTypeHex) == 0x0A;
    }

    private boolean isUtcSyncCommand(int type, int subType) {
        return (type & 0xFF) == 0xF1 && (subType & 0xFF) == 0x0A;
    }

    private int parseHexByte(String value) {
        if (StrUtil.isBlank(value)) return -1;
        String normalized = value.trim();
        if (normalized.startsWith("0x") || normalized.startsWith("0X")) {
            normalized = normalized.substring(2);
        }
        if (!normalized.matches("(?i)^[0-9a-f]{1,2}$")) return -1;
        return Integer.parseInt(normalized, 16);
    }

    private long unsignedInt32(byte[] content) {
        if (content == null || content.length < 4) return 0L;
        return ((long) content[0] & 0xFFL) << 24
                | ((long) content[1] & 0xFFL) << 16
                | ((long) content[2] & 0xFFL) << 8
                | ((long) content[3] & 0xFFL);
    }

    private SelfIotCommandDO persist(GatewayCommandRequest request, String gatewayMac,
                                     long protocolCommandId, Object payload) {
        SelfIotCommandDO command = buildCommand(request, gatewayMac, protocolCommandId, payload);
        return commandRecordService.createAndDispatch(command);
    }

    private SelfIotCommandDO buildCommand(GatewayCommandRequest request, String gatewayMac,
                                          long protocolCommandId, Object payload) {
        SelfIotCommandDO command = new SelfIotCommandDO();
        command.setProtocolCommandId(protocolCommandId);
        command.setStoreId(request.getStoreId());
        command.setRoomId(request.getRoomId());
        command.setBindId(request.getBindId());
        command.setDeviceId(request.getDeviceId());
        command.setDeviceMac(normalizeMac(StrUtil.blankToDefault(request.getDeviceMac(), gatewayMac)));
        command.setGatewayDeviceId(request.getGatewayDeviceId());
        command.setGatewayMac(gatewayMac);
        command.setCommandType(request.getCommandType());
        command.setCommandName(request.getCommandName());
        command.setAction(request.getAction());
        command.setSourceType(request.getSourceType());
        Object persistedPayload = attachAuditMetadata(payload, request);
        command.setPayloadJson(JsonUtils.toJsonString(persistedPayload == null ? Collections.emptyMap() : persistedPayload));
        command.setExpireTime(LocalDateTime.now().plusSeconds(resolveExpireSeconds(request.getExpireSeconds())));
        command.setStatus(0);
        command.setRetryCount(0);
        command.setMaxRetry(0);
        command.setDeleted(false);
        command.setResultCode("CREATED");
        command.setResultMsg(StrUtil.blankToDefault(request.getResultMsg(), "命令已进入公共GatewayCommandService，等待统一Dispatcher投递"));
        return command;
    }


    /**
     * 审计元数据与设备协议 payload 同库存入，但只作为 JSON 上下文，不参与 0x50 帧编码。
     * 这样 after-commit 异步投递、补偿 Job 重试时仍能识别 PC/B端/C端/第三方调用来源。
     */
    private Object attachAuditMetadata(Object payload, GatewayCommandRequest request) {
        if (!(payload instanceof Map)) return payload;
        Map<String, Object> enriched = toStringObjectMap(payload);
        Map<String, Object> audit = GatewayAuditContextResolver.resolve(request.getSourceChannel());
        audit.put("sourceType", request.getSourceType());
        if (request.getStoreId() != null) audit.put("storeId", request.getStoreId());
        if (request.getRoomId() != null) audit.put("roomId", request.getRoomId());
        if (request.getDeviceId() != null) audit.put("deviceId", request.getDeviceId());
        if (request.getBindId() != null) audit.put("bindId", request.getBindId());
        enriched.put("_audit", audit);
        return enriched;
    }

    private void preflightBusinessProtocol(GatewayCommandRequest request, String gatewayMac, long protocolCommandId) {
        if (!"mqtt".equalsIgnoreCase(dispatchProperties.getChannel())) {
            return;
        }
        Map<String, Object> payloadMap = toStringObjectMap(request.getPayload());
        // 显式frame/cmdType由动态协议入口负责，不再二次按action编码。
        if (payloadMap.containsKey("frameHex") || payloadMap.containsKey("payloadHex")
                || payloadMap.containsKey("cmdType") || payloadMap.containsKey("cmdTypeHex")
                || payloadMap.containsKey("cmdSubType") || payloadMap.containsKey("cmdSubTypeHex")) {
            return;
        }
        LklGatewayBleProtocol.buildDefaultDownlink(
                gatewayMac,
                protocolCommandId,
                normalizeMac(StrUtil.blankToDefault(request.getDeviceMac(), gatewayMac)),
                request.getAction(),
                payloadMap);
    }

    private long resolveProtocolCommandId(String gatewayMac, Object payload, Long requestedProtocolCommandId) {
        Long frameCommandId = extractFrameCommandId(payload);
        if (requestedProtocolCommandId != null && frameCommandId != null
                && !Objects.equals(requestedProtocolCommandId, frameCommandId)) {
            throw exception(HOTEL_GATEWAY_COMMAND_261, requestedProtocolCommandId, frameCommandId);
        }
        Long fixed = requestedProtocolCommandId != null ? requestedProtocolCommandId : frameCommandId;
        if (fixed != null) {
            commandIdGenerator.assertAvailable(gatewayMac, fixed);
            return fixed;
        }
        return commandIdGenerator.next(gatewayMac);
    }

    private Long extractFrameCommandId(Object payload) {
        if (!(payload instanceof Map)) {
            return null;
        }
        Map<?, ?> map = (Map<?, ?>) payload;
        Object frameValue = map.get("frameHex");
        if (frameValue == null) {
            frameValue = map.get("payloadHex");
        }
        if (frameValue == null || StrUtil.isBlank(String.valueOf(frameValue))) {
            return null;
        }
        return LklGatewayMqttFrameCodec.parseDownlink(
                LklHexUtils.fromHex(String.valueOf(frameValue))).getCommandId();
    }

    private Map<String, Object> toStringObjectMap(Object payload) {
        if (!(payload instanceof Map)) {
            return new LinkedHashMap<>();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        ((Map<?, ?>) payload).forEach((key, value) -> {
            if (key != null) result.put(String.valueOf(key), value);
        });
        return result;
    }

    private int resolveExpireSeconds(Integer value) {
        return value == null ? 30 : Math.max(1, value);
    }

    private void requireRequest(GatewayCommandRequest request) {
        if (request == null) throw exception(HOTEL_GATEWAY_COMMAND_262);
        if (StrUtil.isBlank(request.getGatewayMac())) throw exception(HOTEL_GATEWAY_COMMAND_263);
        if (StrUtil.isBlank(request.getCommandType())) throw exception(HOTEL_GATEWAY_COMMAND_264);
        if (StrUtil.isBlank(request.getAction())) throw exception(HOTEL_GATEWAY_COMMAND_265);
    }

    private String normalizeMac(String mac) {
        if (mac == null) return null;
        String value = mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
        if (!value.matches("^[0-9A-F]{12}$")) {
            throw exception(HOTEL_GATEWAY_COMMAND_266, mac);
        }
        return value;
    }
}
