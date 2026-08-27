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
import com.nexloko.lkl.module.hotel.service.iot.mqtt.DownlinkCommandContext;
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

    @Resource
    private LklMqttTemplate lklMqttTemplate;

    @PermitAll
    @GetMapping("/connection-status")
    @Operation(summary = "调试：查看lkl-server自身MQTT连接状态（不是网关设备在线状态）")
    public CommonResult<java.util.Map<String, Object>> connectionStatus() {
        return success(lklMqttTemplate.diagnostics());
    }

    @PermitAll
    @PostMapping("/publish-service")
    @Operation(summary = "调试：后台发布网关下行service二进制payload")
    public CommonResult<LklGatewayMqttDebugPublishRespVO> publishService(@Valid @RequestBody LklGatewayMqttDebugPublishReqVO reqVO) throws Exception {
        byte[] payload = resolvePayload(reqVO);
        LklGatewayMqttFrame frame = LklGatewayMqttFrameCodec.parseDownlink(payload);
        String gatewayMac = normalizeMac(reqVO.getGatewayMac());
        if (!gatewayMac.equals(frame.getGatewayMac())) {
            throw new IllegalArgumentException("请求gatewayMac与payload内gatewayMac不一致: request="
                    + gatewayMac + ", payload=" + frame.getGatewayMac());
        }

        String topic = LklMqttTopicBuilder.service(reqVO.getProductKey(), gatewayMac);
        int qos = reqVO.getQos() == null ? DEFAULT_QOS : reqVO.getQos();
        boolean retained = Boolean.TRUE.equals(reqVO.getRetained());

        if (!lklMqttTemplate.isConnected()) {
            String message = "后台lkl-server的MQTT客户端未READY，网关设备在线不代表后台发布客户端在线。diagnostics="
                    + lklMqttTemplate.diagnostics();
            log.warn("[LKL网关MQTT联调][下行拒绝][{}]", message);
            return error(500, message);
        }
        try {
            lklMqttTemplate.publish(topic, payload, qos, retained).get(PUBLISH_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (Exception ex) {
            Throwable cause = rootCause(ex);
            String message = "后台MQTT发布失败: " + (cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage());
            log.error("[LKL网关MQTT联调][下行发布失败][topic={}, diagnostics={}]",
                    topic, lklMqttTemplate.diagnostics(), cause);
            return error(500, message);
        }

        LklGatewayMqttDebugPublishRespVO resp = new LklGatewayMqttDebugPublishRespVO();
        resp.setTopic(topic);
        resp.setPayloadHex(LklHexUtils.toHex(payload));
        resp.setPayloadBytes(payload.length);
        resp.setQos(qos);
        resp.setRetained(retained);
        resp.setMqttConnected(lklMqttTemplate.isConnected());
        resp.setProtocolVersion(lklMqttTemplate.protocolVersion() == null
                ? null : lklMqttTemplate.protocolVersion().name());
        resp.setSubscribeByMqttFx(topic);
        resp.setServerSubscribe(LklMqttTopicBuilder.sharedEvent());
        resp.setCommandId(frame.getCommandId());
        resp.setCommandIdHex(frame.getCommandIdHex());
        resp.setDownlinkTrailerPresent(false);
        resp.setCheckPasswordHex(null);
        resp.setChecksumHex(null);

        DownlinkCommandContext logContext = DownlinkCommandContext.from(topic, frame);
        logContext.setQos(qos);
        logContext.setRetained(retained);
        logContext.setMqttProtocol(resp.getProtocolVersion());
        logContext.setMqttConnected(resp.getMqttConnected());
        log.info("[LKL网关MQTT联调][下行发布完成][结构化明细] {}",
                JsonUtils.toJsonString(logContext.toLogMap()));
        return success(resp);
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

    private byte[] resolvePayload(LklGatewayMqttDebugPublishReqVO reqVO) {
        if (StrUtil.isNotBlank(reqVO.getPayloadHex())) {
            byte[] payload = LklHexUtils.fromHex(reqVO.getPayloadHex());
            LklGatewayMqttFrameCodec.parseDownlink(payload);
            return payload;
        }
        if (StrUtil.isBlank(reqVO.getCmdTypeHex()) || StrUtil.isBlank(reqVO.getCmdSubTypeHex())) {
            throw new IllegalArgumentException("payloadHex为空时，cmdTypeHex和cmdSubTypeHex不能为空");
        }
        if (StrUtil.isNotBlank(reqVO.getContentHex()) && reqVO.getContentText() != null) {
            throw new IllegalArgumentException("contentHex与contentText只能填写一个");
        }
        byte[] content;
        if (StrUtil.isNotBlank(reqVO.getContentHex())) {
            content = LklHexUtils.fromHex(reqVO.getContentHex());
        } else if (reqVO.getContentText() != null) {
            content = reqVO.getContentText().getBytes(StandardCharsets.UTF_8);
        } else {
            content = new byte[0];
        }
        long commandId = reqVO.getCommandId() == null
                ? LklGatewayMqttFrameCodec.currentCommandId() : reqVO.getCommandId();
        if (StrUtil.isNotBlank(reqVO.getCheckPasswordHex()) || StrUtil.isNotBlank(reqVO.getChecksumHex())) {
            throw new IllegalArgumentException("新版MQTT下行协议已确认不需要checkPassword/checksum，请删除这两个字段后再下发");
        }
        return LklGatewayMqttFrameCodec.buildDownlinkHex(
                reqVO.getGatewayMac(), commandId,
                reqVO.getCmdTypeHex(), reqVO.getCmdSubTypeHex(), LklHexUtils.toHex(content));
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
