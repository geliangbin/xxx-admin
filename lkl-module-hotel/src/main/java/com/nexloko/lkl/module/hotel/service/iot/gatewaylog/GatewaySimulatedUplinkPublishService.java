package com.nexloko.lkl.module.hotel.service.iot.gatewaylog;

import com.nexloko.lkl.framework.iot.core.LklMqttTemplate;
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

    public void publish(String topic, byte[] payload, LklGatewayMqttFrame frame,
                        int qos, boolean retained, long timeoutSeconds) throws Exception {
        String ingestId = captureService.simulatedUp(topic, payload, frame, qos, retained);
        try {
            mqttTemplate.publish(topic, payload, qos, retained).get(timeoutSeconds, TimeUnit.SECONDS);
            captureService.downResult(ingestId, "BROKER_ACCEPTED", null);
        } catch (TimeoutException ex) {
            captureService.downResult(ingestId, "UNKNOWN", "PUBLISH_TIMEOUT");
            throw ex;
        } catch (Exception ex) {
            captureService.downResult(ingestId, "FAILED", ex.getClass().getSimpleName());
            throw ex;
        }
    }
}
