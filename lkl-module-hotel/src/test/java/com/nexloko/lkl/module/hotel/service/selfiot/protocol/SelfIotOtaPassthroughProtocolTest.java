package com.nexloko.lkl.module.hotel.service.selfiot.protocol;

import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.LklGatewayUplinkContentParser;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SelfIotOtaPassthroughProtocolTest {

    @Test
    void shouldWrapDoorLockOtaBodyWithF301AndChildMac() {
        String gatewayMac = "ED9DB319AEFE";
        String childMac = "FF27DBBB806D";
        byte[] body = "{\"type\":\"ota_upgrade\",\"version\":\"1.2.3\",\"url\":\"https://fw.example/a.bin\"}"
                .getBytes(StandardCharsets.UTF_8);

        byte[] payload = LklGatewayBleProtocol.buildBlePassthroughDownlink(
                gatewayMac, 0x01020304L, childMac, body);
        LklGatewayMqttFrame frame = LklGatewayMqttFrameCodec.parseDownlink(payload);

        assertEquals("F3", frame.getCommandTypeHex());
        assertEquals("01", frame.getCommandSubTypeHex());
        assertEquals(childMac + LklHexUtils.toHex(body), frame.getContentHex());
    }

    @Test
    void shouldRejectPassthroughBodyLargerThanOneByteLengthBudget() {
        assertThrows(IllegalArgumentException.class, () ->
                LklGatewayBleProtocol.buildBlePassthroughDownlink(
                        "ED9DB319AEFE", 1L, "FF27DBBB806D", new byte[250]));
    }

    @Test
    void shouldDecodeC401DoorLockOtaReplyText() {
        String childMac = "FF27DBBB806D";
        byte[] reply = "{\"type\":\"ota_reply\",\"success\":true,\"firmwareVersion\":\"1.2.3\"}"
                .getBytes(StandardCharsets.UTF_8);
        byte[] content = new byte[6 + reply.length];
        System.arraycopy(LklHexUtils.fromHex(childMac), 0, content, 0, 6);
        System.arraycopy(reply, 0, content, 6, reply.length);

        LklGatewayUplinkContentParser.DecodedContent decoded =
                LklGatewayUplinkContentParser.parse(0xC4, 0x01, content);

        assertEquals(childMac, decoded.getFields().get("lockMac"));
        assertEquals(new String(reply, StandardCharsets.UTF_8), decoded.getFields().get("lockLogText"));
    }
}
