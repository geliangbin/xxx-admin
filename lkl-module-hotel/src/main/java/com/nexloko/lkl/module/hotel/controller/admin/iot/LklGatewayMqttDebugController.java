package com.nexloko.lkl.module.hotel.controller.admin.iot;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.iot.core.LklMqttTemplate;
import com.nexloko.lkl.framework.iot.core.LklMqttTopicBuilder;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayMqttDebugPublishEventReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayMqttDebugPublishEventRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayMqttDebugPublishReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayMqttDebugPublishRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayMqttDebugSubscribeInfoRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.SelfIotMqttCommandHistoryRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.SelfIotMqttEventRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.service.iot.command.CommandAckPolicyResolver;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayCommandService;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayDynamicCommandRequest;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayDynamicCommandResult;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.DownlinkCommandContext;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotDeviceService;
import com.nexloko.lkl.module.hotel.service.selfiot.impl.SelfIotGatewayDispatchProperties;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.LklGatewayUplinkContentParser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.annotation.security.PermitAll;
import javax.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Arrays;
import java.util.stream.Collectors;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.error;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

/**
 * LKL 网关 MQTT 联调接口。
 *
 * <p>只在 lkl.iot.gateway.debug.enabled=true 时注册，用于 mqtt.fx / EMQX 联调。</p>
 */
@Tag(name = "管理后台 - LKL网关MQTT联调")
@Slf4j
@RestController
@RequestMapping("/iot/mqtt-gateway/debug")
@Validated
@ConditionalOnProperty(prefix = "lkl.iot.gateway.debug", name = "enabled", havingValue = "true")
public class LklGatewayMqttDebugController {

    private static final int DEFAULT_QOS = 1;
    private static final long PUBLISH_TIMEOUT_SECONDS = 10L;
    private static final int DEBUG_RESPONSE_TIMEOUT_SECONDS = 120;

    @Resource private LklMqttTemplate lklMqttTemplate;
    @Resource private GatewayCommandService gatewayCommandService;
    @Resource private SelfIotCommandMapper commandMapper;
    @Resource private DeviceMapper deviceMapper;
    @Resource private RoomDeviceBindMapper roomDeviceBindMapper;
    @Resource private SelfIotGatewayDispatchProperties gatewayDispatchProperties;
    @Resource private SelfIotDeviceService selfIotDeviceService;

    @PermitAll
    @GetMapping("/connection-status")
    @Operation(summary = "调试：查看lkl-server自身MQTT连接状态（不是网关设备在线状态）")
    public CommonResult<Map<String, Object>> connectionStatus() {
        return success(lklMqttTemplate.diagnostics());
    }

    @PermitAll
    @PostMapping("/publish-service")
    @Operation(summary = "调试：通过公共GatewayCommandService创建正式命令并统一发布网关下行")
    public CommonResult<LklGatewayMqttDebugPublishRespVO> publishService(
            @Valid @RequestBody LklGatewayMqttDebugPublishReqVO reqVO) {
        String gatewayMac = normalizeMac(reqVO.getGatewayMac());
        validateDebugTransport(reqVO);

        // Debug 只放宽“必须绑定房间/必须存在设备主数据”的业务前置条件，
        // 命令创建、commandId、0x50组帧、持久化和Dispatcher与真实业务完全共用。
        DeviceDO gatewayDevice = deviceMapper.selectByDeviceMac(gatewayMac);
        if (gatewayDevice != null && Boolean.TRUE.equals(gatewayDevice.getDeleted())) {
            gatewayDevice = null;
        }
        RoomDeviceBindDO gatewayBind = roomDeviceBindMapper.selectActiveByDeviceMac(gatewayMac);

        GatewayDynamicCommandRequest commandRequest = new GatewayDynamicCommandRequest();
        commandRequest.setStoreId(gatewayBind == null ? null : gatewayBind.getStoreId());
        commandRequest.setRoomId(gatewayBind == null ? null : gatewayBind.getRoomId());
        commandRequest.setBindId(gatewayBind == null ? null : gatewayBind.getId());
        commandRequest.setDeviceId(gatewayDevice == null ? null : gatewayDevice.getId());
        commandRequest.setDeviceMac(gatewayMac);
        commandRequest.setGatewayDeviceId(gatewayDevice == null ? null : gatewayDevice.getId());
        commandRequest.setGatewayMac(gatewayMac);
        commandRequest.setCommandType("mqtt_dynamic");
        commandRequest.setCommandName("MQTT联调公共Service");
        commandRequest.setAction("mqtt_dynamic");
        commandRequest.setSourceType(CommandAckPolicyResolver.SOURCE_DEBUG);
        commandRequest.setExpireSeconds(reqVO.getExpireSeconds() == null
                ? DEBUG_RESPONSE_TIMEOUT_SECONDS
                : Math.max(DEBUG_RESPONSE_TIMEOUT_SECONDS, reqVO.getExpireSeconds()));
        commandRequest.setResultMsg("Debug命令已进入公共GatewayCommandService，与真实设备控制共用Dispatcher");
        commandRequest.setPayloadHex(reqVO.getPayloadHex());
        commandRequest.setCommandId(reqVO.getCommandId());
        commandRequest.setCmdTypeHex(reqVO.getCmdTypeHex());
        commandRequest.setCmdSubTypeHex(reqVO.getCmdSubTypeHex());
        commandRequest.setContentHex(reqVO.getContentHex());
        commandRequest.setContentText(reqVO.getContentText());

        GatewayDynamicCommandResult submitted = gatewayCommandService.submitDynamic(commandRequest);
        LklGatewayMqttFrame frame = submitted.getFrame();
        byte[] payload = frame.getRawPayload();
        SelfIotCommandDO latest = commandMapper.selectById(submitted.getPersistedCommand().getId());
        if (latest == null) latest = submitted.getPersistedCommand();

        String productKey = configuredProductKey();
        int qos = configuredQos();
        String topic = LklMqttTopicBuilder.service(productKey, gatewayMac);

        LklGatewayMqttDebugPublishRespVO resp = new LklGatewayMqttDebugPublishRespVO();
        resp.setCommandNo(latest.getCommandNo());
        resp.setStatus(latest.getStatus());
        resp.setResultCode(latest.getResultCode());
        resp.setResultMsg(latest.getResultMsg());
        resp.setAckMode(latest.getAckMode());
        resp.setSourceType(latest.getSourceType());
        resp.setTopic(topic);
        resp.setPayloadHex(LklHexUtils.toHex(payload));
        resp.setPayloadBytes(payload.length);
        resp.setQos(qos);
        resp.setRetained(false);
        resp.setMqttConnected(lklMqttTemplate.isConnected());
        resp.setProtocolVersion(lklMqttTemplate.protocolVersion() == null ? null : lklMqttTemplate.protocolVersion().name());
        resp.setSubscribeByMqttFx(topic);
        resp.setServerSubscribe(LklMqttTopicBuilder.sharedEvent());
        resp.setCommandId(frame.getCommandId());
        resp.setCommandIdHex(frame.getCommandIdHex());
        resp.setDownlinkTrailerPresent(false);
        resp.setCheckPasswordHex(null);
        resp.setChecksumHex(null);

        DownlinkCommandContext logContext = DownlinkCommandContext.from(topic, frame);
        logContext.setCommandNo(latest.getCommandNo());
        logContext.setAction(latest.getAction());
        logContext.setQos(qos);
        logContext.setRetained(false);
        logContext.setMqttProtocol(resp.getProtocolVersion());
        logContext.setMqttConnected(resp.getMqttConnected());
        log.info("[LKL网关MQTT联调][公共GatewayCommandService][ackMode={}, sourceType={}, status={}, resultCode={}][结构化明细] {}",
                latest.getAckMode(), latest.getSourceType(), latest.getStatus(), latest.getResultCode(),
                JsonUtils.toJsonString(logContext.toLogMap()));
        return success(resp);
    }


    @PermitAll
    @GetMapping("/commands")
    @Operation(summary = "调试：查询当前网关正式下行历史（不要求房间/设备绑定）")
    public CommonResult<List<SelfIotMqttCommandHistoryRespVO>> listDebugCommands(
            @RequestParam("gatewayMac") String gatewayMac,
            @RequestParam(value = "cmdType", required = false) String cmdType,
            @RequestParam(value = "cmdSubType", required = false) String cmdSubType,
            @RequestParam(value = "limit", defaultValue = "50") Integer limit) {
        return success(selfIotDeviceService.listRecentMqttCommandsForDebug(
                gatewayMac, cmdType, cmdSubType, limit));
    }

    @PermitAll
    @GetMapping("/events")
    @Operation(summary = "调试：查询当前网关真实上行事件（不要求房间/设备绑定）")
    public CommonResult<List<SelfIotMqttEventRespVO>> listDebugEvents(
            @RequestParam("gatewayMac") String gatewayMac,
            @RequestParam(value = "logId", required = false) Long logId,
            @RequestParam(value = "afterId", required = false) Long afterId,
            @RequestParam(value = "limit", defaultValue = "50") Integer limit) {
        return success(selfIotDeviceService.listRecentMqttEventsForDebug(
                gatewayMac, logId, afterId, limit));
    }

    @PermitAll
    @GetMapping("/events/replies")
    @Operation(summary = "调试：按commandId批量精确补偿查询设备回复，避免afterId并发提交漏读")
    public CommonResult<List<SelfIotMqttEventRespVO>> listDebugReplies(
            @RequestParam("gatewayMac") String gatewayMac,
            @RequestParam("commandIds") String commandIds,
            @RequestParam(value = "limit", defaultValue = "200") Integer limit) {
        List<Long> ids = Arrays.stream(commandIds == null ? new String[0] : commandIds.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(value -> {
                    try {
                        return Long.parseUnsignedLong(value);
                    } catch (NumberFormatException ex) {
                        throw new IllegalArgumentException("commandIds包含非法uint32值: " + value);
                    }
                })
                .distinct()
                .limit(100)
                .collect(Collectors.toList());
        return success(selfIotDeviceService.listMqttRepliesForDebug(gatewayMac, ids, limit));
    }

    @PermitAll
    @PostMapping("/publish-event")
    @Operation(summary = "调试：模拟网关发布上行event并返回协议解析结果")
    public CommonResult<LklGatewayMqttDebugPublishEventRespVO> publishEvent(
            @Valid @RequestBody LklGatewayMqttDebugPublishEventReqVO reqVO) throws Exception {
        byte[] protocolPayload = resolveUplinkPayload(reqVO);
        LklGatewayMqttFrame frame = LklGatewayMqttFrameCodec.parseUplink(protocolPayload);
        String gatewayMac = normalizeMac(reqVO.getGatewayMac());
        if (!gatewayMac.equals(frame.getGatewayMac())) {
            throw new IllegalArgumentException("请求gatewayMac与payload内gatewayMac不一致: request="
                    + gatewayMac + ", payload=" + frame.getGatewayMac());
        }

        boolean publishAsHexText = Boolean.TRUE.equals(reqVO.getPublishAsHexText());
        byte[] mqttPayload = publishAsHexText
                ? LklHexUtils.toHex(protocolPayload).getBytes(StandardCharsets.US_ASCII)
                : protocolPayload;
        // 发布前再走一次与真实订阅处理器相同的入口，确保二进制与 ASCII HEX 兼容模式都可解析。
        LklGatewayMqttFrameCodec.parseUplinkPayload(mqttPayload);

        String topic = LklMqttTopicBuilder.event(reqVO.getProductKey(), gatewayMac);
        int qos = reqVO.getQos() == null ? DEFAULT_QOS : reqVO.getQos();
        boolean retained = Boolean.TRUE.equals(reqVO.getRetained());
        if (!lklMqttTemplate.isConnected()) {
            String message = "后台lkl-server的MQTT客户端未READY，无法模拟上行。diagnostics="
                    + lklMqttTemplate.diagnostics();
            log.warn("[LKL网关MQTT联调][模拟上行拒绝][{}]", message);
            return error(500, message);
        }
        try {
            lklMqttTemplate.publish(topic, mqttPayload, qos, retained)
                    .get(PUBLISH_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (Exception ex) {
            Throwable cause = rootCause(ex);
            String message = "后台MQTT发布失败: " + (cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage());
            log.error("[LKL网关MQTT联调][模拟上行发布失败][topic={}, diagnostics={}]",
                    topic, lklMqttTemplate.diagnostics(), cause);
            return error(500, message);
        }

        LklGatewayUplinkContentParser.DecodedContent decoded =
                LklGatewayUplinkContentParser.parse(frame.getCommandType(), frame.getCommandSubType(), frame.getContent());
        LklGatewayMqttDebugPublishEventRespVO resp = new LklGatewayMqttDebugPublishEventRespVO();
        resp.setTopic(topic);
        resp.setPayloadHex(LklHexUtils.toHex(mqttPayload));
        resp.setPayloadBytes(mqttPayload.length);
        resp.setQos(qos);
        resp.setRetained(retained);
        resp.setMqttConnected(lklMqttTemplate.isConnected());
        resp.setProtocolVersion(lklMqttTemplate.protocolVersion() == null
                ? null : lklMqttTemplate.protocolVersion().name());
        resp.setSubscribeByMqttFx(topic);
        resp.setServerSubscribe(LklMqttTopicBuilder.sharedEvent());
        resp.setPayloadEncoding(publishAsHexText ? "ASCII_HEX_TEXT_COMPAT" : "BINARY");
        resp.setProtocolPayloadHex(frame.getRawPayloadHex());
        resp.setProtocolPayloadBytes(frame.getRawPayload().length);
        resp.setUtcSeconds(frame.getUtcSeconds());
        resp.setUtcTime(frame.getUtcInstant() == null ? null : frame.getUtcInstant().toString());
        resp.setLogId(frame.getLogId());
        resp.setLogIdHex(frame.getLogIdHex());
        resp.setLogTypeHex(frame.getCommandTypeHex());
        resp.setLogSubTypeHex(frame.getCommandSubTypeHex());
        resp.setEventName(decoded.getEventName());
        resp.setContentLength(frame.getContentLength());
        resp.setContentHex(frame.getContentHex());
        resp.setDecoded(decoded.getFields());
        resp.setWarnings(decoded.getWarnings());
        if (publishAsHexText) {
            resp.getWarnings().add("本次故意以ASCII HEX文本发布，仅用于验证兼容解析；正式设备应发送原始二进制");
        }

        log.info("[LKL网关MQTT联调][上行发布完成] topic={}, encoding={}, mqttPayloadBytes={}, protocolPayloadHex={}",
                topic, resp.getPayloadEncoding(), mqttPayload.length,
                LklHexUtils.abbreviateHex(protocolPayload, 160));
        return success(resp);
    }

    @PermitAll
    @GetMapping("/subscribe-info")
    @Operation(summary = "调试：查看mqtt.fx订阅/发布Topic与示例Payload")
    public CommonResult<LklGatewayMqttDebugSubscribeInfoRespVO> subscribeInfo(@RequestParam("productKey") String productKey,
                                                                              @RequestParam("gatewayMac") String gatewayMac) {
        String mac = normalizeMac(gatewayMac);
        LklGatewayMqttDebugSubscribeInfoRespVO resp = new LklGatewayMqttDebugSubscribeInfoRespVO();
        resp.setServiceTopic(LklMqttTopicBuilder.service(productKey, mac));
        resp.setEventTopic(LklMqttTopicBuilder.event(productKey, mac));
        resp.setServerSharedEventTopic(LklMqttTopicBuilder.sharedEvent());
        resp.setMqttFxGatewaySubscribeTopic(resp.getServiceTopic());
        resp.setMqttFxGatewayPublishTopic(resp.getEventTopic());
        resp.setExampleDownlinkPayloadHex(LklGatewayMqttFrameCodec.payloadHexForDownlink(
                mac, 0x65D46A20L, 0xF0, 0x01,
                "nexloko".getBytes(StandardCharsets.UTF_8)));
        // C1/01 网关5分钟事件包：18字节content，mqtt.fx必须用HEX/Binary模式发送真实byte[]。
        String gatewaySnapshot = mac + "05" + "AABBCCDDEEFF" + "03" + "10" + "01" + "01" + "01";
        resp.setExampleUplinkPayloadHex(LklGatewayMqttFrameCodec.payloadHexForUplink(
                mac, 0x65D46A20L, 1, 0xC1, 0x01, LklHexUtils.fromHex(gatewaySnapshot)));
        return success(resp);
    }


    private void validateDebugTransport(LklGatewayMqttDebugPublishReqVO reqVO) {
        if (StrUtil.isNotBlank(reqVO.getCheckPasswordHex()) || StrUtil.isNotBlank(reqVO.getChecksumHex())) {
            throw new IllegalArgumentException("新版下行协议不再接受checkPasswordHex/checksumHex，请删除旧版尾部校验字段");
        }
        String configuredProductKey = configuredProductKey();
        if (!configuredProductKey.equals(reqVO.getProductKey().trim())) {
            throw new IllegalArgumentException("Debug下发必须与真实业务使用同一个productKey: configured="
                    + configuredProductKey + ", request=" + reqVO.getProductKey());
        }
        int configuredQos = configuredQos();
        if (reqVO.getQos() != null && reqVO.getQos() != configuredQos) {
            throw new IllegalArgumentException("Debug下发QoS必须与真实业务一致: configured="
                    + configuredQos + ", request=" + reqVO.getQos());
        }
        if (Boolean.TRUE.equals(reqVO.getRetained())) {
            throw new IllegalArgumentException("Debug下发必须与真实业务一致：retained=false");
        }
    }

    private String configuredProductKey() {
        return StrUtil.blankToDefault(gatewayDispatchProperties.getProductKey(), "GATEWAY_BASIC");
    }

    private int configuredQos() {
        Integer qos = gatewayDispatchProperties.getMqttQos();
        int value = qos == null ? DEFAULT_QOS : qos;
        if (value < 0 || value > 2) throw new IllegalStateException("MQTT QoS配置非法: " + value);
        return value;
    }

    private byte[] resolveUplinkPayload(LklGatewayMqttDebugPublishEventReqVO reqVO) {
        if (StrUtil.isNotBlank(reqVO.getPayloadHex())) {
            byte[] payload = LklHexUtils.fromHex(reqVO.getPayloadHex());
            LklGatewayMqttFrameCodec.parseUplink(payload);
            return payload;
        }
        if (StrUtil.isBlank(reqVO.getLogTypeHex()) || StrUtil.isBlank(reqVO.getLogSubTypeHex())) {
            throw new IllegalArgumentException("payloadHex为空时，logTypeHex和logSubTypeHex不能为空");
        }
        byte[] content;
        if (StrUtil.isNotBlank(reqVO.getContentHex())) {
            content = LklHexUtils.fromHex(reqVO.getContentHex());
        } else if (reqVO.getContentText() != null) {
            content = reqVO.getContentText().getBytes(StandardCharsets.UTF_8);
        } else {
            content = new byte[0];
        }
        long utcSeconds = reqVO.getUtcSeconds() == null
                ? Instant.now().getEpochSecond() : reqVO.getUtcSeconds();
        long logId = reqVO.getLogId() == null ? 1L : reqVO.getLogId();
        return LklGatewayMqttFrameCodec.buildUplinkHex(
                reqVO.getGatewayMac(), utcSeconds, logId,
                reqVO.getLogTypeHex(), reqVO.getLogSubTypeHex(), LklHexUtils.toHex(content));
    }

    private Throwable rootCause(Throwable throwable) {
        Throwable current = throwable;
        int guard = 0;
        while (current != null && current.getCause() != null && current.getCause() != current && guard++ < 8) {
            current = current.getCause();
        }
        return current == null ? throwable : current;
    }

    private String normalizeMac(String mac) {
        return mac == null ? null : mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }
}
