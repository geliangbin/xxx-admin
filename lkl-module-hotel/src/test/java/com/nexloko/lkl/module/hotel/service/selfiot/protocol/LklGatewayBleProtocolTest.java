package com.nexloko.lkl.module.hotel.service.selfiot.protocol;

import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LklGatewayBleProtocolTest {

    private static final String GATEWAY = "9B443D6E0096";
    private static final String LOCK = "EE13BCE17727";
    private static final long ID = 0x12345678L;

    @Test
    void documentedF00401ShouldEncodeFirstDirectLock() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("positionNo", 1);
        payload.put("childMac", LOCK);
        LklGatewayMqttFrame frame = parse(LklGatewayBleProtocol.buildDefaultDownlink(
                GATEWAY, ID, LOCK, "bind_child", payload));
        assertEquals("F0", frame.getCommandTypeHex());
        assertEquals("04", frame.getCommandSubTypeHex());
        assertEquals("01" + LOCK, frame.getContentHex());
    }

    @Test
    void f004ShouldEncodeSlotsUpToTwentyAndRejectTwentyOne() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("childMac", LOCK);

        payload.put("positionNo", 2);
        LklGatewayMqttFrame slot2 = parse(LklGatewayBleProtocol.buildDefaultDownlink(
                GATEWAY, ID, LOCK, "bind_child", payload));
        assertEquals("02" + LOCK, slot2.getContentHex());

        payload.put("positionNo", 3);
        LklGatewayMqttFrame slot3 = parse(LklGatewayBleProtocol.buildDefaultDownlink(
                GATEWAY, ID, LOCK, "bind_child", payload));
        assertEquals("03" + LOCK, slot3.getContentHex());

        payload.put("positionNo", 20);
        LklGatewayMqttFrame slot20 = parse(LklGatewayBleProtocol.buildDefaultDownlink(
                GATEWAY, ID, LOCK, "bind_child", payload));
        assertEquals("14" + LOCK, slot20.getContentHex());

        payload.put("positionNo", 21);
        assertThrows(IllegalArgumentException.class, () ->
                LklGatewayBleProtocol.buildDefaultDownlink(GATEWAY, ID, LOCK, "bind_child", payload));
    }

    @Test
    void unbindShouldEncodeZeroMarkerPlusRealMacAndIgnoreOriginalSlot() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("positionNo", 1);
        payload.put("childMac", LOCK);
        LklGatewayMqttFrame slot1 = parse(LklGatewayBleProtocol.buildDefaultDownlink(
                GATEWAY, ID, LOCK, "unbind_child", payload));
        assertEquals("F0", slot1.getCommandTypeHex());
        assertEquals("04", slot1.getCommandSubTypeHex());
        assertEquals("00" + LOCK, slot1.getContentHex());

        payload.put("positionNo", 20);
        LklGatewayMqttFrame slot20 = parse(LklGatewayBleProtocol.buildDefaultDownlink(
                GATEWAY, ID, LOCK, "unbind_child", payload));
        assertEquals("00" + LOCK, slot20.getContentHex());
    }

    @Test
    void unbindWithoutOriginalSlotShouldStillUseTargetMac() {
        LklGatewayMqttFrame frame = parse(LklGatewayBleProtocol.buildDefaultDownlink(
                GATEWAY, ID, LOCK, "unbind_child", new LinkedHashMap<>()));
        assertEquals("00" + LOCK, frame.getContentHex());
    }

    @Test
    void lockControlMustUseBlePassthroughWithRealPayload() {
        assertThrows(IllegalArgumentException.class, () ->
                LklGatewayBleProtocol.buildDefaultDownlink(
                        GATEWAY, ID, LOCK, "open", new LinkedHashMap<>()));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("lockCommandHex", "A10203");
        LklGatewayMqttFrame frame = parse(LklGatewayBleProtocol.buildDefaultDownlink(
                GATEWAY, ID, LOCK, "close", payload));
        assertEquals("F3", frame.getCommandTypeHex());
        assertEquals("01", frame.getCommandSubTypeHex());
        assertEquals(LOCK + "A10203", frame.getContentHex());
    }

    @Test
    void queryStatusShouldRequestC1SnapshotForGatewayOrChild() {
        LklGatewayMqttFrame frame = parse(LklGatewayBleProtocol.buildDefaultDownlink(
                GATEWAY, ID, LOCK, "query_status", new LinkedHashMap<>()));
        assertEquals("F2", frame.getCommandTypeHex());
        assertEquals("03", frame.getCommandSubTypeHex());
        assertEquals("FF", frame.getContentHex());
    }

    @Test
    void childPowerAddressingShouldFailClosed() {
        assertThrows(UnsupportedOperationException.class, () ->
                LklGatewayBleProtocol.buildDefaultDownlink(
                        GATEWAY, ID, LOCK, "turn_on", new LinkedHashMap<>()));
    }

    @Test
    void gatewayOtaMustUseDocumentedF109WithProtocolVersionByte() {
        Map<String, Object> payload = otaPayload(GATEWAY);
        LklGatewayMqttFrame frame = parse(LklGatewayBleProtocol.buildDefaultDownlink(
                GATEWAY, ID, GATEWAY, "upgrade", payload));
        assertEquals("F1", frame.getCommandTypeHex());
        assertEquals("09", frame.getCommandSubTypeHex());
        assertEquals("25", frame.getContentHex());
    }

    @Test
    void childOtaMustFailClosedUntilSubDeviceProtocolIsDefined() {
        Map<String, Object> payload = otaPayload(LOCK);
        payload.put("positionNo", 3);
        assertThrows(UnsupportedOperationException.class, () ->
                LklGatewayBleProtocol.buildDefaultDownlink(GATEWAY, ID, LOCK, "upgrade", payload));
    }

    @Test
    void otaWithoutProtocolVersionMustBeRejected() {
        Map<String, Object> payload = otaPayload(GATEWAY);
        payload.remove("protocolVersion");
        assertThrows(IllegalArgumentException.class, () ->
                LklGatewayBleProtocol.buildDefaultDownlink(GATEWAY, ID, GATEWAY, "upgrade", payload));
    }

    @Test
    void otaProtocolVersionMustFitOneHexByte() {
        Map<String, Object> payload = otaPayload(GATEWAY);
        payload.put("protocolVersion", "2234");
        assertThrows(IllegalArgumentException.class, () ->
                LklGatewayBleProtocol.buildDefaultDownlink(GATEWAY, ID, GATEWAY, "upgrade", payload));
    }

    private Map<String, Object> otaPayload(String targetMac) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("productId", "e6cf1296");
        payload.put("targetMac", targetMac);
        payload.put("hardwareVersion", "1.0");
        payload.put("fileUrl", "https://fw.example.com/gateway-v1.2.0.bin");
        payload.put("firmwareVersion", "v2.3");
        payload.put("protocolVersion", "25");
        payload.put("time", 1788460000000L);
        return payload;
    }

    private LklGatewayMqttFrame parse(byte[] bytes) {
        return LklGatewayMqttFrameCodec.parseDownlink(bytes);
    }
}
