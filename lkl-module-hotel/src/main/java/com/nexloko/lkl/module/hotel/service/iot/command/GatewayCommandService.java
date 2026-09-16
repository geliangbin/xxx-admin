package com.nexloko.lkl.module.hotel.service.iot.command;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.service.selfiot.impl.SelfIotGatewayDispatchProperties;
import com.nexloko.lkl.module.hotel.service.selfiot.protocol.LklGatewayBleProtocol;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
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
        requireRequest(request);
        String gatewayMac = normalizeMac(request.getGatewayMac());

        LklGatewayMqttFrame frame;
        byte[] frameBytes;
        long protocolCommandId;
        if (StrUtil.isNotBlank(request.getPayloadHex())) {
            frameBytes = LklHexUtils.fromHex(request.getPayloadHex());
            frame = LklGatewayMqttFrameCodec.parseDownlink(frameBytes);
            if (!Objects.equals(gatewayMac, frame.getGatewayMac())) {
                throw new IllegalArgumentException("请求gatewayMac与payloadHex内gatewayMac不一致: request="
                        + gatewayMac + ", payload=" + frame.getGatewayMac());
            }
            Long requested = request.getCommandId() != null
                    ? request.getCommandId() : request.getRequestedProtocolCommandId();
            if (requested != null && !Objects.equals(requested, frame.getCommandId())) {
                throw new IllegalArgumentException("请求commandId与payloadHex内commandId不一致: request="
                        + requested + ", frame=" + frame.getCommandId());
            }
            protocolCommandId = frame.getCommandId();
            commandIdGenerator.assertAvailable(gatewayMac, protocolCommandId);
        } else {
            if (StrUtil.isBlank(request.getCmdTypeHex()) || StrUtil.isBlank(request.getCmdSubTypeHex())) {
                throw new IllegalArgumentException("payloadHex为空时cmdTypeHex/cmdSubTypeHex不能为空");
            }
            if (StrUtil.isNotBlank(request.getContentHex()) && request.getContentText() != null) {
                throw new IllegalArgumentException("contentHex与contentText只能填写一个");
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

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("cmdType", frame.getCommandTypeHex());
        payload.put("cmdSubType", frame.getCommandSubTypeHex());
        payload.put("contentHex", frame.getContentHex());
        payload.put("contentLength", frame.getContentLength());
        payload.put("commandId", frame.getCommandId());
        payload.put("commandIdHex", frame.getCommandIdHex());
        payload.put("downlinkTrailerPresent", false);
        payload.put("frameHex", LklHexUtils.toHex(frameBytes));
        if (CommandAckPolicyResolver.SOURCE_DEBUG.equalsIgnoreCase(request.getSourceType())) {
            payload.put("debug", true);
        }

        SelfIotCommandDO command = buildCommand(request, gatewayMac, protocolCommandId, payload);
        SelfIotCommandDO persisted = commandRecordService.createAndDispatch(command);
        return new GatewayDynamicCommandResult(command, persisted, frame);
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
        command.setPayloadJson(JsonUtils.toJsonString(payload == null ? Collections.emptyMap() : payload));
        command.setExpireTime(LocalDateTime.now().plusSeconds(resolveExpireSeconds(request.getExpireSeconds())));
        command.setStatus(0);
        command.setRetryCount(0);
        command.setMaxRetry(0);
        command.setDeleted(false);
        command.setResultCode("CREATED");
        command.setResultMsg(StrUtil.blankToDefault(request.getResultMsg(), "命令已进入公共GatewayCommandService，等待统一Dispatcher投递"));
        return command;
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
            throw new IllegalArgumentException("请求commandId与frameHex内commandId不一致: request="
                    + requestedProtocolCommandId + ", frame=" + frameCommandId);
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
        if (request == null) throw new IllegalArgumentException("command request不能为空");
        if (StrUtil.isBlank(request.getGatewayMac())) throw new IllegalArgumentException("gatewayMac不能为空");
        if (StrUtil.isBlank(request.getCommandType())) throw new IllegalArgumentException("commandType不能为空");
        if (StrUtil.isBlank(request.getAction())) throw new IllegalArgumentException("action不能为空");
    }

    private String normalizeMac(String mac) {
        if (mac == null) return null;
        String value = mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
        if (!value.matches("^[0-9A-F]{12}$")) {
            throw new IllegalArgumentException("MAC必须为12位HEX: " + mac);
        }
        return value;
    }
}
