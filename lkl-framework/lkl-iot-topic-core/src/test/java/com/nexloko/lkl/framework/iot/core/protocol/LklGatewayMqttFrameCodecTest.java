package com.nexloko.lkl.framework.iot.core.protocol;

import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import org.testng.annotations.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LklGatewayMqttFrameCodecTest {

    private static final String MAC = "9B443D6E0096";

    @Test
    void shouldBuildAndParseBinaryUplink() {
        byte[] content = LklHexUtils.fromHex("F001076E65786C6F6B6F");
        byte[] payload = LklGatewayMqttFrameCodec.buildUplink(
                MAC, 0x6A89674AL, 1, 0xC3, 0x02, content);

        assertEquals("519B443D6E00966A89674A000001C3020AF001076E65786C6F6B6F",
                LklHexUtils.toHex(payload));
        LklGatewayMqttFrame frame = LklGatewayMqttFrameCodec.parseUplink(payload);
        assertEquals(MAC, frame.getGatewayMac());
        assertEquals(0x6A89674AL, frame.getUtcSeconds());
        assertEquals(1, frame.getLogId());
        assertEquals("C3", frame.getCommandTypeHex());
        assertEquals("02", frame.getCommandSubTypeHex());
        assertEquals("F001076E65786C6F6B6F", frame.getContentHex());
    }

    @Test
    void shouldCompatiblyParseAsciiHexTransport() {
        String frameHex = "519B443D6E00966A89674A000001C3020AF001076E65786C6F6B6F";
        byte[] mqttPayload = frameHex.getBytes(StandardCharsets.US_ASCII);

        LklGatewayMqttFrame frame = LklGatewayMqttFrameCodec.parseUplinkPayload(mqttPayload);

        assertEquals(frameHex, frame.getRawPayloadHex());
        assertEquals("C3", frame.getCommandTypeHex());
        assertEquals("02", frame.getCommandSubTypeHex());
    }

    @Test
    void shouldExplainWrongCompactCommandLayout() {
        String wrong = "519B443D6E0096F001076E65786C6F6B6F";

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> LklGatewayMqttFrameCodec.parseUplinkPayload(
                        wrong.getBytes(StandardCharsets.US_ASCII)));

        assertTrue(ex.getMessage().contains("ASCII HEX文本"));
        assertTrue(ex.getMessage().contains("错误的上行短帧"));
        assertTrue(ex.getMessage().contains("C3/02"));
    }

    @Test
    void shouldRejectOutOfRangeUplinkHeaderFields() {
        assertThrows(IllegalArgumentException.class, () ->
                LklGatewayMqttFrameCodec.buildUplink(MAC, -1, 1, 0xC1, 1, new byte[0]));
        assertThrows(IllegalArgumentException.class, () ->
                LklGatewayMqttFrameCodec.buildUplink(MAC, 0, 0x1000000, 0xC1, 1, new byte[0]));
    }

    @Test
    void shouldNotMisclassifyValidFrameWhoseUtcLooksLikeCompactCommand() {
        byte[] payload = LklGatewayMqttFrameCodec.buildUplink(
                MAC, 0xF0010700L, 1, 0xC1, 0x01, new byte[0]);

        LklGatewayMqttFrame frame = LklGatewayMqttFrameCodec.parseUplink(payload);

        assertEquals(0xF0010700L, frame.getUtcSeconds());
        assertEquals(0, frame.getContentLength());
    }
}
