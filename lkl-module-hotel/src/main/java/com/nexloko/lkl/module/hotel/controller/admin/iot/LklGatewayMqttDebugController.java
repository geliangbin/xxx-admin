package com.nexloko.lkl.module.hotel.controller.admin.iot;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.iot.core.LklMqttTemplate;
import com.nexloko.lkl.framework.iot.core.LklMqttTopicBuilder;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayMqttDebugPublishReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayMqttDebugPublishRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayMqttDebugSubscribeInfoRespVO;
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
import java.util.concurrent.TimeUnit;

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

        lklMqttTemplate.publish(topic, payload, qos, retained).get(PUBLISH_TIMEOUT_SECONDS, TimeUnit.SECONDS);

        LklGatewayMqttDebugPublishRespVO resp = new LklGatewayMqttDebugPublishRespVO();
        resp.setTopic(topic);
        resp.setPayloadHex(LklHexUtils.toHex(payload));
        resp.setPayloadBytes(payload.length);
        resp.setQos(qos);
        resp.setRetained(retained);
        resp.setMqttConnected(lklMqttTemplate.isConnected());
        resp.setProtocolVersion(lklMqttTemplate.protocolVersion() == null ? null : lklMqttTemplate.protocolVersion().name());
        resp.setSubscribeByMqttFx(topic);
        resp.setServerSubscribe(LklMqttTopicBuilder.sharedEvent());

        log.info("[LKL网关MQTT联调][下行发布完成] topic={}, payloadBytes={}, payloadHex={}",
                topic, payload.length, LklHexUtils.abbreviateHex(payload, 160));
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
                mac, 0xF0, 0x01, "nexloko".getBytes(StandardCharsets.UTF_8)));
        // C1/01 网关5分钟事件包：18字节content，mqtt.fx必须用HEX/Binary模式发送真实byte[]。
        String gatewaySnapshot = mac + "05" + "AABBCCDDEEFF" + "03" + "10" + "01" + "01" + "01";
        resp.setExampleUplinkPayloadHex("51" + mac + "65D46A20" + "000001" + "C10112" + gatewaySnapshot);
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
        byte[] content;
        if (StrUtil.isNotBlank(reqVO.getContentHex())) {
            content = LklHexUtils.fromHex(reqVO.getContentHex());
        } else if (reqVO.getContentText() != null) {
            content = reqVO.getContentText().getBytes(StandardCharsets.UTF_8);
        } else {
            content = new byte[0];
        }
        return LklGatewayMqttFrameCodec.buildDownlinkHex(
                reqVO.getGatewayMac(), reqVO.getCmdTypeHex(), reqVO.getCmdSubTypeHex(), LklHexUtils.toHex(content));
    }

    private String normalizeMac(String mac) {
        return mac == null ? null : mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }
}
