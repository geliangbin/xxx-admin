package com.nexloko.lkl.module.hotel.service.iot.gatewaylog;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import com.nexloko.lkl.framework.iot.core.LklMqttTemplate;
import com.nexloko.lkl.framework.iot.core.LklMqttPublishRequest;
import com.nexloko.lkl.framework.iot.core.MqttProtocolVersion;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Shared simulated 0x51 publish boundary; does not imply true ingress or ACK. */
@Service
@RequiredArgsConstructor
public class GatewaySimulatedUplinkPublishService {
    private final LklMqttTemplate mqttTemplate;
    private final GatewayLogCaptureService captureService;

    public String publish(String topic, byte[] payload, LklGatewayMqttFrame frame,
                          int qos, boolean retained, long timeoutSeconds) throws Exception {
        return publish(topic, payload, frame, qos, retained, timeoutSeconds, "OBSERVE_ONLY");
    }

    public String publish(String topic, byte[] payload, LklGatewayMqttFrame frame,
                          int qos, boolean retained, long timeoutSeconds, String simulationMode) throws Exception {
        String normalizedMode = "BUSINESS_FLOW".equalsIgnoreCase(simulationMode) ? "BUSINESS_FLOW" : "OBSERVE_ONLY";
        if (mqttTemplate.protocolVersion() != MqttProtocolVersion.MQTT_5_0) {
            throw exception(HOTEL_GATEWAY_SIMULATED_UPLINK_PUBLISH_213);
        }
        String ingestId = captureService.simulatedUp(topic, payload, frame, qos, retained, normalizedMode);
        try {
            LklMqttPublishRequest publishRequest = LklMqttPublishRequest.of(topic, payload)
                    .qos(qos).retained(retained)
                    .userProperty("x-nexloko-simulation-id", ingestId)
                    .userProperty("x-nexloko-simulation-mode", normalizedMode)
                    .userProperty("x-nexloko-simulation-marker", "true");
            mqttTemplate.publish(publishRequest).get(timeoutSeconds, TimeUnit.SECONDS);
            captureService.downResult(ingestId, "BROKER_ACCEPTED", null);
            return ingestId;
        } catch (TimeoutException ex) {
            captureService.downResult(ingestId, "UNKNOWN", "PUBLISH_TIMEOUT");
            throw ex;
        } catch (Exception ex) {
            captureService.downResult(ingestId, "FAILED", ex.getClass().getSimpleName());
            throw ex;
        }
    }
}
