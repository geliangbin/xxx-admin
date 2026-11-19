package com.nexloko.lkl.module.hotel.service.selfiot.impl;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.iot.core.LklMqttPublishRequest;
import com.nexloko.lkl.framework.iot.core.LklMqttTemplate;
import com.nexloko.lkl.framework.iot.core.LklMqttTopicBuilder;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.DownlinkCommandContext;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.SelfGatewayExchangeAuditService;
import com.nexloko.lkl.module.hotel.service.iot.gatewaylog.GatewayLogCaptureService;
import com.nexloko.lkl.module.hotel.service.iot.status.GatewayOnlineGuardService;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotCommandDispatcher;
import com.nexloko.lkl.module.hotel.service.selfiot.protocol.LklGatewayBleProtocol;
import lombok.extern.slf4j.Slf4j;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 自有 IoT MQTT 命令下发实现。
 *
 * <p>发布 Topic：sys/{productKey}/{gatewayMac}/thing/service。</p>
 * <p>Payload：真实 byte[]，不是 HEX 字符串。</p>
 */
@Slf4j
public class MqttSelfIotCommandDispatcher implements SelfIotCommandDispatcher {

    private final SelfIotGatewayDispatchProperties properties;
    private final LklMqttTemplate mqttTemplate;
    private final GatewayOnlineGuardService gatewayOnlineGuardService;
    private final GatewayLogCaptureService gatewayLogCaptureService;
    private final SelfGatewayExchangeAuditService exchangeAuditService;

    public MqttSelfIotCommandDispatcher(SelfIotGatewayDispatchProperties properties,
                                        LklMqttTemplate mqttTemplate,
                                        GatewayOnlineGuardService gatewayOnlineGuardService,
                                        GatewayLogCaptureService gatewayLogCaptureService,
                                        SelfGatewayExchangeAuditService exchangeAuditService) {
        this.properties = properties;
        this.mqttTemplate = mqttTemplate;
        this.gatewayOnlineGuardService = gatewayOnlineGuardService;
        this.gatewayLogCaptureService = gatewayLogCaptureService;
        this.exchangeAuditService = exchangeAuditService;
    }

    @Override
    public boolean dispatch(SelfIotCommandDO command) {
        if (command == null) {
            log.warn("[SelfIotMqttDispatcher][dispatch][command为空]");
            return false;
        }
        if (mqttTemplate == null) {
            log.error("[SelfIotMqttDispatcher][dispatch][mqttTemplate为空][commandNo={}]", command.getCommandNo());
            return false;
        }
        if (!mqttTemplate.isConnected()) {
            command.setResultCode("MQTT_NOT_READY");
            command.setResultMsg("后台lkl-server的MQTT客户端未READY（与网关设备在线状态无关），等待补偿投递");
            log.warn("[SelfIotMqttDispatcher][dispatch][后台MQTT未READY][commandNo={}, gatewayMac={}, diagnostics={}]",
                    command.getCommandNo(), command.getGatewayMac(), mqttTemplate.diagnostics());
            return false;
        }
        String gatewayMac = normalizeMac(command.getGatewayMac());
        if (StrUtil.isBlank(gatewayMac)) {
            log.error("[SelfIotMqttDispatcher][dispatch][gatewayMac为空，不能下发][commandNo={}, deviceMac={}]",
                    command.getCommandNo(), command.getDeviceMac());
            return false;
        }
        String productKey = StrUtil.blankToDefault(properties.getProductKey(), "GATEWAY_BASIC");
        String topic = LklMqttTopicBuilder.service(productKey, gatewayMac);

        // 第二道在线守卫：Controller 校验通过之后，网关仍可能在真正 publish 前掉线。
        // Dispatcher 再查一次 iot_device_session，避免竞态窗口把控制指令盲发出去。
        GatewayOnlineGuardService.GatewayOnlineSnapshot gatewayOnline =
                gatewayOnlineGuardService.query(productKey, gatewayMac);
        if (!gatewayOnline.isOnline()) {
            if (!gatewayOnline.isDeviceFound()) {
                command.setResultCode("GATEWAY_NOT_IN_STOCK");
                command.setResultMsg("当前网关 " + gatewayMac + " 未入库或不存在，已阻止 MQTT 下发");
            } else {
                command.setResultCode("GATEWAY_OFFLINE");
                command.setResultMsg("当前网关 " + gatewayMac + " 不在线（"
                        + gatewayOnline.getStatusMessage() + "），已阻止 MQTT 下发");
            }
            log.warn(
                    "!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!! "
                            + "【当前网关】【Dispatcher下发阻断】【{}】"
                            + "[gatewayMac={}]"
                            + "[commandNo={}]"
                            + "[clientId={}]"
                            + "[onlineStatus={}]"
                            + "[lastSeenAt={}]"
                            + "[statusCode={}]"
                            + "[statusMessage={}] "
                            + "!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!",
                    gatewayOnline.isDeviceFound() ? "网关离线" : "网关未入库/不存在",
                    gatewayMac,
                    command.getCommandNo(),
                    gatewayOnline.getClientId(),
                    gatewayOnline.getOnlineStatus(),
                    gatewayOnline.getLastSeenAt(),
                    gatewayOnline.getStatusCode(),
                    gatewayOnline.getStatusMessage()
            );
            return false;
        }

        byte[] payload;
        LklGatewayMqttFrame frame;
        try {
            payload = resolvePayload(command, gatewayMac);
            frame = LklGatewayMqttFrameCodec.parseDownlink(payload);
        } catch (Exception ex) {
            command.setResultCode("PROTOCOL_INVALID");
            command.setResultMsg(ex.getMessage());
            log.error("[SelfIotMqttDispatcher][dispatch][组帧失败][commandNo={}, action={}]",
                    command.getCommandNo(), command.getAction(), ex);
            return false;
        }

        int qos = properties.getMqttQos() == null ? 1 : properties.getMqttQos();
        if (qos < 0 || qos > 2) {
            command.setResultCode("PROTOCOL_INVALID");
            command.setResultMsg("MQTT QoS只允许0/1/2，实际=" + qos);
            return false;
        }
        long timeout = properties.getMqttPublishTimeoutMillis() == null || properties.getMqttPublishTimeoutMillis() <= 0
                ? 10000L : properties.getMqttPublishTimeoutMillis();
        DownlinkCommandContext logContext = DownlinkCommandContext.from(topic, frame);
        logContext.setCommandNo(command.getCommandNo());
        logContext.setAction(command.getAction());
        logContext.setQos(qos);
        logContext.setRetained(false);
        logContext.setMqttProtocol(mqttTemplate.protocolVersion() == null
                ? null : mqttTemplate.protocolVersion().name());
        logContext.setMqttConnected(mqttTemplate.isConnected());
        String logDetail = JsonUtils.toJsonString(logContext.toLogMap());
        try {
            long remainingSeconds = resolveRemainingSeconds(command);
            if (remainingSeconds <= 0) {
                command.setResultCode("EXPIRED_BEFORE_PUBLISH");
                command.setResultMsg("命令在MQTT发布前已过期");
                return false;
            }
            LklMqttPublishRequest request = LklMqttPublishRequest.of(topic, payload)
                    .qos(qos)
                    .retained(false)
                    .messageExpiry(Duration.ofSeconds(remainingSeconds));

            log.info(
                    ">>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>> "
                            + "【当前网关】【调用LklMqtt5Template.publish()之前】"
                            + "[gatewayMac={}]"
                            + "[commandNo={}]"
                            + "[protocolCommandId={}]"
                            + "[topic={}]"
                            + "[qos={}]"
                            + "[payloadBytes={}]"
                            + "[messageExpirySeconds={}] "
                            + ">>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>",
                    gatewayMac,
                    command.getCommandNo(),
                    command.getProtocolCommandId(),
                    topic,
                    qos,
                    payload.length,
                    remainingSeconds
            );

            // Per actual publish attempt (including retries), capture the exact final bytes.
            String auditIngestId = gatewayLogCaptureService.down(command, topic, payload, frame, qos);
            Instant dispatchAt = Instant.now();
            try {
                mqttTemplate.publish(request).get(timeout, TimeUnit.MILLISECONDS);
                gatewayLogCaptureService.downResult(auditIngestId, "BROKER_ACCEPTED", null);
            } catch (TimeoutException ex) {
                gatewayLogCaptureService.downResult(auditIngestId, "UNKNOWN", "PUBLISH_TIMEOUT");
                throw ex;
            } catch (Exception ex) {
                gatewayLogCaptureService.downResult(auditIngestId, "FAILED", ex.getClass().getSimpleName());
                throw ex;
            }

            log.info(
                    "<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<< "
                            + "【当前网关】【调用LklMqtt5Template.publish()之后】【Broker已接受】"
                            + "[gatewayMac={}]"
                            + "[commandNo={}]"
                            + "[protocolCommandId={}]"
                            + "[topic={}] "
                            + "<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<",
                    gatewayMac,
                    command.getCommandNo(),
                    command.getProtocolCommandId(),
                    topic
            );

            exchangeAuditService.brokerAccepted(command, frame, dispatchAt);
            command.setResultCode("BROKER_ACCEPTED");
            command.setResultMsg("MQTT Broker已接受消息，等待设备业务回执");
            log.info("[SelfIotMqttDispatcher][dispatch][Broker已接受][messageExpirySeconds={}][下行结构化明细] {}",
                    remainingSeconds, logDetail);
            return true;
        } catch (TimeoutException ex) {
            log.error(
                    "!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!! "
                            + "【当前网关】【调用LklMqtt5Template.publish()之后】【等待超时】"
                            + "[gatewayMac={}]"
                            + "[commandNo={}]"
                            + "[topic={}] "
                            + "!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!",
                    gatewayMac, command.getCommandNo(), topic, ex);
            // Future超时后无法证明 Broker 一定没收到。非幂等控制命令不能自动重发。
            command.setResultCode("PUBLISH_RESULT_UNKNOWN");
            command.setResultMsg("MQTT发布等待超时，Broker是否已接受未知；为避免重复控制不自动重发");
            log.error("[SelfIotMqttDispatcher][dispatch][发布结果未知][下行结构化明细] detail={}", logDetail, ex);
            return false;
        } catch (Exception ex) {
            log.error(
                    "!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!! "
                            + "【当前网关】【调用LklMqtt5Template.publish()之后】【发布失败】"
                            + "[gatewayMac={}]"
                            + "[commandNo={}]"
                            + "[topic={}]"
                            + "[error={}] "
                            + "!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!",
                    gatewayMac, command.getCommandNo(), topic, ex.getMessage(), ex);
            command.setResultCode("PUBLISH_FAILED");
            command.setResultMsg("MQTT发布失败: " + ex.getMessage());
            log.error("[SelfIotMqttDispatcher][dispatch][发布失败][下行结构化明细] detail={}", logDetail, ex);
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    private byte[] resolvePayload(SelfIotCommandDO command, String gatewayMac) {
        Map<String, Object> payloadMap = parsePayload(command.getPayloadJson());
        long protocolCommandId = command.getProtocolCommandId() == null
                ? LklGatewayMqttFrameCodec.currentCommandId() : command.getProtocolCommandId();

        String frameHex = firstText(payloadMap.get("frameHex"), payloadMap.get("payloadHex"));
        if (StrUtil.isNotBlank(frameHex)) {
            byte[] payload = LklHexUtils.fromHex(frameHex);
            LklGatewayMqttFrame frame = LklGatewayMqttFrameCodec.parseDownlink(payload);
            if (!gatewayMac.equals(frame.getGatewayMac())) {
                throw exception(HOTEL_MQTT_SELF_IOT_COMMAND_DISPATCHER_459, gatewayMac, frame.getGatewayMac());
            }
            if (frame.getCommandId() != protocolCommandId) {
                throw exception(HOTEL_MQTT_SELF_IOT_COMMAND_DISPATCHER_460, protocolCommandId, frame.getCommandId());
            }
            return payload;
        }

        String cmdTypeHex = firstText(payloadMap.get("cmdTypeHex"), payloadMap.get("cmdType"));
        String cmdSubTypeHex = firstText(payloadMap.get("cmdSubTypeHex"), payloadMap.get("cmdSubType"));
        String contentHex = firstText(payloadMap.get("contentHex"), payloadMap.get("content"));
        String contentText = firstText(payloadMap.get("contentText"));
        rejectObsoleteTrailer(payloadMap);

        if (StrUtil.isNotBlank(cmdTypeHex) && StrUtil.isNotBlank(cmdSubTypeHex)) {
            if (StrUtil.isNotBlank(contentHex) && contentText != null) {
                throw exception(HOTEL_MQTT_SELF_IOT_COMMAND_DISPATCHER_461);
            }
            byte[] content = StrUtil.isNotBlank(contentHex)
                    ? LklHexUtils.fromHex(contentHex)
                    : (contentText == null ? new byte[0] : contentText.getBytes(StandardCharsets.UTF_8));
            return LklGatewayMqttFrameCodec.buildDownlinkHex(
                    gatewayMac, protocolCommandId, cmdTypeHex, cmdSubTypeHex,
                    LklHexUtils.toHex(content));
        }

        return buildByAction(command, gatewayMac, protocolCommandId, payloadMap);
    }

    private byte[] buildByAction(SelfIotCommandDO command,
                                 String gatewayMac,
                                 long protocolCommandId,
                                 Map<String, Object> payloadMap) {
        rejectObsoleteTrailer(payloadMap);
        return LklGatewayBleProtocol.buildDefaultDownlink(
                gatewayMac, protocolCommandId, command.getDeviceMac(), command.getAction(), payloadMap);
    }

    private void rejectObsoleteTrailer(Map<String, Object> payloadMap) {
        if (payloadMap == null) {
            return;
        }
        String checkPasswordHex = firstText(payloadMap.get("checkPasswordHex"));
        String checksumHex = firstText(payloadMap.get("checksumHex"));
        if (StrUtil.isNotBlank(checkPasswordHex) || StrUtil.isNotBlank(checksumHex)) {
            throw exception(HOTEL_MQTT_SELF_IOT_COMMAND_DISPATCHER_462);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parsePayload(String payloadJson) {
        if (StrUtil.isBlank(payloadJson)) {
            return Collections.emptyMap();
        }
        Map<String, Object> map = JsonUtils.parseObject(payloadJson, Map.class);
        return map == null ? Collections.emptyMap() : map;
    }

    private String firstText(Object... values) {
        if (values == null) {
            return null;
        }
        for (Object value : values) {
            if (value == null) {
                continue;
            }
            String text = String.valueOf(value).trim();
            if (StrUtil.isNotBlank(text)) {
                return text;
            }
        }
        return null;
    }

    private long resolveRemainingSeconds(SelfIotCommandDO command) {
        if (command == null || command.getExpireTime() == null) {
            return 30L;
        }
        long seconds = Duration.between(LocalDateTime.now(), command.getExpireTime()).getSeconds();
        // MQTT5 Message Expiry 是秒；小于1秒按1秒，已过期返回0。
        return seconds < 0 ? 0L : Math.max(1L, seconds);
    }

    private String normalizeMac(String mac) {
        return mac == null ? null : mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }
}
