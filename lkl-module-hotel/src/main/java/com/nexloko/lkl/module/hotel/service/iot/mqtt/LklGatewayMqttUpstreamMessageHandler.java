package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import static com.nexloko.lkl.module.hotel.exception.HotelExceptionSupport.exceptionWithCause;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import com.nexloko.lkl.framework.iot.core.LklMqttMessage;
import com.nexloko.lkl.framework.iot.core.LklMqttMessageHandler;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklMqttPayloadLogSanitizer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import com.nexloko.lkl.module.hotel.service.iot.gatewaylog.GatewayLogCaptureService;
import java.util.UUID;
import java.util.Arrays;
import java.util.List;

@Slf4j
@Component
public class LklGatewayMqttUpstreamMessageHandler
        implements LklMqttMessageHandler {

    @Resource
    private UplinkEventDispatcher dispatcher;

    @Resource
    private UplinkEventCategoryResolver categoryResolver;

    @Resource
    private GatewayLogCaptureService gatewayLogCaptureService;


    @Override
    public boolean supports(LklMqttMessage message) {
        return message != null
                && message.getTopicInfo() != null
                && message.getTopicInfo().isEvent();
    }


    @Override
    public void handle(LklMqttMessage message) {
        byte[] receivedPayload = message.getPayload();
        byte[] protocolPayload;
        List<LklGatewayMqttFrame> frames;
        try {
            protocolPayload = LklGatewayMqttFrameCodec.normalizeUplinkPayload(receivedPayload);
            frames = LklGatewayMqttFrameCodec.parseUplinkPayloads(receivedPayload);
        } catch (RuntimeException ex) {
            gatewayLogCaptureService.invalidUp(message, ex);
            throw ex;
        }
        String mqttIngressId = UUID.randomUUID().toString();
        boolean asciiHexCompatibility = !Arrays.equals(receivedPayload, protocolPayload);

        if (frames.size() > 1) {
            log.info("[LKL网关MQTT上行][检测到连续多帧] topic={}, frameCount={}, receivedBytes={}, protocolPayloadHex={}",
                    message.getTopic(), frames.size(), protocolPayload.length,
                    LklMqttPayloadLogSanitizer.safeHex(protocolPayload, 200));
        }

        RuntimeException firstFailure = null;
        for (int i = 0; i < frames.size(); i++) {
            LklGatewayMqttFrame frame = frames.get(i);
            UplinkEventContext context;
            try {
                context = UplinkEventContext.from(message, frame, categoryResolver);
            } catch (RuntimeException ex) {
                gatewayLogCaptureService.invalidUp(message, ex);
                if (firstFailure == null) firstFailure = ex;
                continue;
            }
            context.setAuditIngestId(gatewayLogCaptureService.up(message, frame, context,
                    mqttIngressId, i, frames.size()));
            if (Boolean.TRUE.equals(context.getSimulated()) && Boolean.TRUE.equals(context.getSimulationDuplicate())) {
                gatewayLogCaptureService.upSimulationDuplicate(context.getAuditIngestId(), context.getGatewayMac());
                log.info("[LKL网关MQTT模拟上行][DUPLICATE] gatewayMac={}, event={}/{}, simulationIngestId={}，重复消息已跳过业务处理",
                        context.getGatewayMac(), context.getLogTypeHex(), context.getLogSubTypeHex(),
                        context.getSimulationIngestId());
                continue;
            }
            if (Boolean.TRUE.equals(context.getSimulated())
                    && "OBSERVE_ONLY".equalsIgnoreCase(context.getSimulationMode())) {
                // Production/test simulation default: prove broker ingress + frame parsing,
                // but never mutate real device status, command ACK, topology or business events.
                gatewayLogCaptureService.upSimulationOnly(context.getAuditIngestId(), context.getGatewayMac());
                log.info("[LKL网关MQTT模拟上行][OBSERVE_ONLY] gatewayMac={}, event={}/{}, simulationIngestId={}, ingestId={}，已跳过真实业务处理",
                        context.getGatewayMac(), context.getLogTypeHex(), context.getLogSubTypeHex(),
                        context.getSimulationIngestId(), context.getAuditIngestId());
                continue;
            }
            if ((frame.getCommandType() & 0xFF) == 0xC1 && (frame.getCommandSubType() & 0xFF) == 0x01) {
                // 这条日志是“Java MQTT消费者真正收到心跳”的边界证据。
                // 设备串口出现 publish 只能证明设备调用过发送；只有这里出现才证明消息已经到达当前后台实例。
                log.info("[网关心跳][MQTT入口已收到] topic={}, gatewayMac={}, logId={}, qos={}, retained={}, mqttReceivedAt={}",
                        message.getTopic(), frame.getGatewayMac(), frame.getLogIdHex(), message.getQos(),
                        message.isRetained(), message.getReceivedAt());
                if (message.getQos() == 0) {
                    log.warn("[网关心跳][上行QoS0风险] gatewayMac={}, logId={}, topic={}，QoS0无PUBACK/重传保证；订阅端配置QoS1不会把发布端QoS0升级成QoS1",
                            frame.getGatewayMac(), frame.getLogIdHex(), message.getTopic());
                }
            }
            if (asciiHexCompatibility) {
                context.getWarnings().add("MQTT payload以ASCII HEX文本发送，后台已兼容解码；正式设备和mqtt.fx应发送原始二进制");
            }
            if (frames.size() > 1) {
                context.getWarnings().add("同一MQTT payload包含连续协议帧，当前为第"
                        + (i + 1) + "/" + frames.size() + "帧，后台已按len拆包处理");
            }
            try {
                // 单个业务帧失败时仍继续处理同一 MQTT payload 中的后续帧。
                // 典型场景为 C3/02 + C5/02 连包：不能因为前一帧落库异常而吞掉终态解绑回执。
                dispatchWithTransientRetry(context);
            } catch (RuntimeException ex) {
                gatewayLogCaptureService.upFailure(context.getAuditIngestId(), ex);
                if (firstFailure == null) firstFailure = ex;
                log.error("[LKL网关MQTT上行][多帧中的单帧处理失败][frameIndex={}/{}, type={}/{}, logId={}]",
                        i + 1, frames.size(), context.getLogTypeHex(), context.getLogSubTypeHex(),
                        context.getLogId(), ex);
            }
        }

        if (asciiHexCompatibility) {
            log.warn("[LKL网关MQTT上行][ASCII HEX兼容解码] topic={}, receivedBytes={}, protocolBytes={}, protocolPayloadHex={}",
                    message.getTopic(), receivedPayload.length, protocolPayload.length,
                    LklMqttPayloadLogSanitizer.safeHex(protocolPayload, 120));
        }
        if (firstFailure != null) {
            throw firstFailure;
        }
    }

    /**
     * QoS1 只保证 MQTT 传输层至少一次，不保证业务数据库一定成功。
     * 这里提供轻量、进程内的短重试；事件表幂等键会拦截已成功落库后的重复执行。
     * 不引入 Kafka，也不进行无限重试。
     */
    private void dispatchWithTransientRetry(UplinkEventContext context) {
        RuntimeException last = null;
        final long[] backoffMillis = {0L, 100L, 300L};
        for (int attempt = 1; attempt <= backoffMillis.length; attempt++) {
            if (backoffMillis[attempt - 1] > 0) {
                try {
                    Thread.sleep(backoffMillis[attempt - 1]);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw exceptionWithCause(HOTEL_LKL_GATEWAY_MQTT_UPSTREAM_MESSAGE_HANDLER_234, ex);
                }
            }
            try {
                dispatcher.dispatch(context);
                return;
            } catch (RuntimeException ex) {
                last = ex;
                log.warn("[LKL网关MQTT上行][业务处理失败][attempt={}/{}] gatewayMac={}, logId={}, type={}/{}, error={}",
                        attempt, backoffMillis.length, context.getGatewayMac(), context.getLogId(),
                        String.format("%02X", context.getLogType()), String.format("%02X", context.getLogSubType()),
                        ex.getMessage());
            }
        }
        throw last == null ? new IllegalStateException("MQTT上行业务处理失败") : last;
    }
}
