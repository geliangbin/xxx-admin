package com.nexloko.lkl.module.hotel.service.selfiot.impl;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.iot.core.LklMqttTemplate;
import com.nexloko.lkl.framework.iot.core.LklMqttTopicBuilder;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.DownlinkCommandContext;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotCommandDispatcher;
import com.nexloko.lkl.module.hotel.service.selfiot.protocol.LklGatewayBleProtocol;
import lombok.extern.slf4j.Slf4j;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.TimeUnit;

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

    public MqttSelfIotCommandDispatcher(SelfIotGatewayDispatchProperties properties, LklMqttTemplate mqttTemplate) {
        this.properties = properties;
        this.mqttTemplate = mqttTemplate;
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
            log.error("[SelfIotMqttDispatcher][dispatch][MQTT未连接][commandNo={}, gatewayMac={}]",
                    command.getCommandNo(), command.getGatewayMac());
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
        byte[] payload;
        LklGatewayMqttFrame frame;
        try {
            payload = resolvePayload(command, gatewayMac);
            frame = LklGatewayMqttFrameCodec.parseDownlink(payload);
        } catch (Exception ex) {
            log.error("[SelfIotMqttDispatcher][dispatch][组帧失败][commandNo={}, action={}, payloadJson={}]",
                    command.getCommandNo(), command.getAction(), command.getPayloadJson(), ex);
            return false;
        }

        int qos = properties.getMqttQos() == null ? 1 : properties.getMqttQos();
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
            mqttTemplate.publish(topic, payload, qos, false).get(timeout, TimeUnit.MILLISECONDS);
            log.info("[SelfIotMqttDispatcher][dispatch][成功][下行结构化明细] {}", logDetail);
            return true;
        } catch (Exception ex) {
            log.error("[SelfIotMqttDispatcher][dispatch][发布失败][下行结构化明细] detail={}, payloadJson={}",
                    logDetail, command.getPayloadJson(), ex);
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
                throw new IllegalArgumentException("命令gatewayMac与frameHex内gatewayMac不一致: command="
                        + gatewayMac + ", frame=" + frame.getGatewayMac());
            }
            if (frame.getCommandId() != protocolCommandId) {
                throw new IllegalArgumentException("命令protocolCommandId与frameHex内commandId不一致: command="
                        + protocolCommandId + ", frame=" + frame.getCommandId());
            }
            return payload;
        }

        String cmdTypeHex = firstText(payloadMap.get("cmdTypeHex"), payloadMap.get("cmdType"));
        String cmdSubTypeHex = firstText(payloadMap.get("cmdSubTypeHex"), payloadMap.get("cmdSubType"));
        String contentHex = firstText(payloadMap.get("contentHex"), payloadMap.get("content"));
        String contentText = firstText(payloadMap.get("contentText"));
        String checkPasswordHex = firstText(payloadMap.get("checkPasswordHex"));
        String checksumHex = firstText(payloadMap.get("checksumHex"));

        if (StrUtil.isNotBlank(cmdTypeHex) && StrUtil.isNotBlank(cmdSubTypeHex)) {
            if (StrUtil.isNotBlank(contentHex) && contentText != null) {
                throw new IllegalArgumentException("contentHex与contentText只能填写一个");
            }
            byte[] content = StrUtil.isNotBlank(contentHex)
                    ? LklHexUtils.fromHex(contentHex)
                    : (contentText == null ? new byte[0] : contentText.getBytes(StandardCharsets.UTF_8));
            boolean hasCheckPassword = StrUtil.isNotBlank(checkPasswordHex);
            boolean hasChecksum = StrUtil.isNotBlank(checksumHex);
            if (hasCheckPassword != hasChecksum) {
                throw new IllegalArgumentException("checkPasswordHex与checksumHex必须同时填写或同时留空");
            }
            if (hasCheckPassword) {
                return LklGatewayMqttFrameCodec.buildDownlinkHex(
                        gatewayMac, protocolCommandId, cmdTypeHex, cmdSubTypeHex,
                        LklHexUtils.toHex(content), checkPasswordHex, checksumHex);
            }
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
        byte[] coreFrame = LklGatewayBleProtocol.buildDefaultDownlink(
                gatewayMac, protocolCommandId, command.getDeviceMac(), command.getAction(), payloadMap);
        String checkPasswordHex = firstText(payloadMap.get("checkPasswordHex"));
        String checksumHex = firstText(payloadMap.get("checksumHex"));
        boolean hasCheckPassword = StrUtil.isNotBlank(checkPasswordHex);
        boolean hasChecksum = StrUtil.isNotBlank(checksumHex);
        if (hasCheckPassword != hasChecksum) {
            throw new IllegalArgumentException("checkPasswordHex与checksumHex必须同时填写或同时留空");
        }
        if (!hasCheckPassword) {
            return coreFrame;
        }
        LklGatewayMqttFrame frame = LklGatewayMqttFrameCodec.parseDownlink(coreFrame);
        return LklGatewayMqttFrameCodec.buildDownlink(
                gatewayMac, protocolCommandId,
                frame.getCommandType(), frame.getCommandSubType(), frame.getContent(),
                LklHexUtils.fromHex(checkPasswordHex),
                LklGatewayMqttFrameCodec.oneByteFromHex(checksumHex, "checksum"));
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

    private String normalizeMac(String mac) {
        return mac == null ? null : mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }
}
