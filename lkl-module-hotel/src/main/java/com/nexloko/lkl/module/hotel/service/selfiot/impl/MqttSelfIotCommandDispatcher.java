package com.nexloko.lkl.module.hotel.service.selfiot.impl;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.iot.core.LklMqttTemplate;
import com.nexloko.lkl.framework.iot.core.LklMqttTopicBuilder;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotCommandDispatcher;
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
        try {
            payload = resolvePayload(command, gatewayMac);
        } catch (Exception ex) {
            log.error("[SelfIotMqttDispatcher][dispatch][组帧失败][commandNo={}, action={}, payloadJson={}]",
                    command.getCommandNo(), command.getAction(), command.getPayloadJson(), ex);
            return false;
        }

        int qos = properties.getMqttQos() == null ? 1 : properties.getMqttQos();
        long timeout = properties.getMqttPublishTimeoutMillis() == null || properties.getMqttPublishTimeoutMillis() <= 0
                ? 10000L : properties.getMqttPublishTimeoutMillis();
        try {
            mqttTemplate.publish(topic, payload, qos, false).get(timeout, TimeUnit.MILLISECONDS);
            log.info("[SelfIotMqttDispatcher][dispatch][成功][commandNo={}, topic={}, qos={}, payloadBytes={}, payloadHex={}]",
                    command.getCommandNo(), topic, qos, payload.length, LklHexUtils.abbreviateHex(payload, 160));
            return true;
        } catch (Exception ex) {
            log.error("[SelfIotMqttDispatcher][dispatch][发布失败][commandNo={}, topic={}, qos={}, payloadHex={}]",
                    command.getCommandNo(), topic, qos, LklHexUtils.abbreviateHex(payload, 160), ex);
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    private byte[] resolvePayload(SelfIotCommandDO command, String gatewayMac) {
        Map<String, Object> payloadMap = parsePayload(command.getPayloadJson());

        String frameHex = firstText(payloadMap.get("frameHex"), payloadMap.get("payloadHex"));
        if (StrUtil.isNotBlank(frameHex)) {
            byte[] payload = LklHexUtils.fromHex(frameHex);
            LklGatewayMqttFrameCodec.parseDownlink(payload);
            return payload;
        }

        String cmdTypeHex = firstText(payloadMap.get("cmdTypeHex"), payloadMap.get("cmdType"));
        String cmdSubTypeHex = firstText(payloadMap.get("cmdSubTypeHex"), payloadMap.get("cmdSubType"));
        String contentHex = firstText(payloadMap.get("contentHex"), payloadMap.get("content"));
        String contentText = firstText(payloadMap.get("contentText"));

        if (StrUtil.isNotBlank(cmdTypeHex) && StrUtil.isNotBlank(cmdSubTypeHex)) {
            byte[] content = StrUtil.isNotBlank(contentHex)
                    ? LklHexUtils.fromHex(contentHex)
                    : (contentText == null ? new byte[0] : contentText.getBytes(StandardCharsets.UTF_8));
            return LklGatewayMqttFrameCodec.buildDownlinkHex(gatewayMac, cmdTypeHex, cmdSubTypeHex, LklHexUtils.toHex(content));
        }

        return buildByAction(command, gatewayMac);
    }

    private byte[] buildByAction(SelfIotCommandDO command, String gatewayMac) {
        String action = command.getAction();
        if ("turn_on".equals(action)) {
            return LklGatewayMqttFrameCodec.buildDownlink(gatewayMac, 0xF1, 0x01, new byte[]{0x01});
        }
        if ("turn_off".equals(action)) {
            return LklGatewayMqttFrameCodec.buildDownlink(gatewayMac, 0xF1, 0x01, new byte[]{0x00});
        }
        if ("query_status".equals(action)) {
            return LklGatewayMqttFrameCodec.buildDownlink(gatewayMac, 0xF2, 0x03, new byte[]{(byte) 0xFF});
        }
        if ("reboot".equals(action)) {
            return LklGatewayMqttFrameCodec.buildDownlink(gatewayMac, 0xF2, 0x10, new byte[]{0x01});
        }
        throw new IllegalArgumentException("当前action没有默认MQTT协议映射，请在payload中传frameHex，或传cmdTypeHex/cmdSubTypeHex/contentHex: action=" + action);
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
