package com.nexloko.lkl.framework.iot.core.protocol;

import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LklGatewayMqttFrameCodecTest {

    private static final String MAC = "9B443D6E0096";
    private static final long COMMAND_ID = 0x6A89674AL;

    @Test
    void shouldBuildAndParseNewDownlinkCoreLayout() {
        byte[] payload = LklGatewayMqttFrameCodec.buildDownlink(
                MAC, COMMAND_ID, 0xF0, 0x01,
                "nexloko".getBytes(StandardCharsets.UTF_8));

        assertEquals("509B443D6E00966A89674AF001076E65786C6F6B6F",
                LklHexUtils.toHex(payload));
        assertEquals(21, payload.length);

        LklGatewayMqttFrame frame = LklGatewayMqttFrameCodec.parseDownlink(payload);
        assertEquals(COMMAND_ID, frame.getCommandId());
        assertEquals("6A89674A", frame.getCommandIdHex());
        assertEquals("F0", frame.getCommandTypeHex());
        assertEquals("01", frame.getCommandSubTypeHex());
        assertEquals(7, frame.getContentLength());
        assertEquals("6E65786C6F6B6F", frame.getContentHex());
        assertFalse(frame.hasDownlinkTrailer());
    }

    @Test
    void shouldRejectLegacyDownlinkTrailerLayout() {
        // 新版下行协议只允许核心帧：50 + MAC(6B) + commandId(4B) + type + subType + len + content。
        // 旧版末尾的 checkPassword(3B) + checksum(1B) 必须拒绝，避免测试继续约束已经废弃的协议格式。
        byte[] legacyPayload = LklHexUtils.fromHex(
                "509B443D6E00966A89674AF001076E65786C6F6B6FA1B2C35E");

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> LklGatewayMqttFrameCodec.parseDownlink(legacyPayload));

        assertTrue(ex.getMessage().contains("新版协议不携带checkPassword/checksum"));
        assertTrue(ex.getMessage().contains("期望总长=21"));
        assertTrue(ex.getMessage().contains("实际=25"));
    }

    @Test
    void shouldBuildAndParseBinaryUplinkWithFourByteLogId() {
        byte[] content = LklHexUtils.fromHex("F001076E65786C6F6B6F");
        byte[] payload = LklGatewayMqttFrameCodec.buildUplink(
                MAC, COMMAND_ID, 0xFEDCBA98L, 0xC3, 0x02, content);

        assertEquals("519B443D6E00966A89674AFEDCBA98C3020AF001076E65786C6F6B6F",
                LklHexUtils.toHex(payload));
        LklGatewayMqttFrame frame = LklGatewayMqttFrameCodec.parseUplink(payload);
        assertEquals(MAC, frame.getGatewayMac());
        assertEquals(COMMAND_ID, frame.getUtcSeconds());
        assertEquals(0xFEDCBA98L, frame.getLogId());
        assertEquals("FEDCBA98", frame.getLogIdHex());
        assertEquals("C3", frame.getCommandTypeHex());
        assertEquals("02", frame.getCommandSubTypeHex());
        assertEquals("F001076E65786C6F6B6F", frame.getContentHex());
    }

    @Test
    void shouldCompatiblyParseAsciiHexTransport() {
        String frameHex = "519B443D6E00966A89674A00000001C3020AF001076E65786C6F6B6F";
        byte[] mqttPayload = frameHex.getBytes(StandardCharsets.US_ASCII);

        LklGatewayMqttFrame frame = LklGatewayMqttFrameCodec.parseUplinkPayload(mqttPayload);

        assertEquals(frameHex, frame.getRawPayloadHex());
        assertEquals(1L, frame.getLogId());
        assertEquals("C3", frame.getCommandTypeHex());
        assertEquals("02", frame.getCommandSubTypeHex());
    }


    @Test
    void shouldSplitRealC302AndC502ConcatenatedPayloadFromGatewayLog() {
        byte[] payload = LklHexUtils.fromHex(
                "51789F3800000D6AA91D4400000006C3020AF0040701FFFFFFFFFFFF"
                        + "51789F3800000D6AA91D4400000006C5020AF00401CDC4D63D55E000");

        List<LklGatewayMqttFrame> frames = LklGatewayMqttFrameCodec.parseUplinkPayloads(payload);

        assertEquals(2, frames.size());
        assertEquals(6L, frames.get(0).getLogId());
        assertEquals("C3", frames.get(0).getCommandTypeHex());
        assertEquals("02", frames.get(0).getCommandSubTypeHex());
        assertEquals(6L, frames.get(1).getLogId());
        assertEquals("C5", frames.get(1).getCommandTypeHex());
        assertEquals("02", frames.get(1).getCommandSubTypeHex());
        assertEquals("F00401CDC4D63D55E000", LklHexUtils.toHex(frames.get(1).getContent()));
    }

    @Test
    void shouldSplitTwoBinaryUplinkFramesFromOneMqttPayload() {
        byte[] c302 = LklGatewayMqttFrameCodec.buildUplink(
                MAC, COMMAND_ID, 7L, 0xC3, 0x02,
                LklHexUtils.fromHex("F0040701FFFFFFFFFFFF"));
        byte[] c502 = LklGatewayMqttFrameCodec.buildUplink(
                MAC, COMMAND_ID, 7L, 0xC5, 0x02,
                LklHexUtils.fromHex("F00401EE13BCE1772700"));
        byte[] mqttPayload = new byte[c302.length + c502.length];
        System.arraycopy(c302, 0, mqttPayload, 0, c302.length);
        System.arraycopy(c502, 0, mqttPayload, c302.length, c502.length);

        List<LklGatewayMqttFrame> frames = LklGatewayMqttFrameCodec.parseUplinkPayloads(mqttPayload);

        assertEquals(2, frames.size());
        assertEquals("C3", frames.get(0).getCommandTypeHex());
        assertEquals("02", frames.get(0).getCommandSubTypeHex());
        assertEquals("C5", frames.get(1).getCommandTypeHex());
        assertEquals("02", frames.get(1).getCommandSubTypeHex());
        assertEquals(7L, frames.get(1).getLogId());
    }

    @Test
    void shouldSplitTwoAsciiHexUplinkFramesFromOneMqttPayload() {
        String c302 = LklHexUtils.toHex(LklGatewayMqttFrameCodec.buildUplink(
                MAC, COMMAND_ID, 8L, 0xC3, 0x02,
                LklHexUtils.fromHex("F0040701FFFFFFFFFFFF")));
        String c502 = LklHexUtils.toHex(LklGatewayMqttFrameCodec.buildUplink(
                MAC, COMMAND_ID, 8L, 0xC5, 0x02,
                LklHexUtils.fromHex("F00401FFFFFFFFFFFF00")));

        List<LklGatewayMqttFrame> frames = LklGatewayMqttFrameCodec.parseUplinkPayloads(
                (c302 + c502).getBytes(StandardCharsets.US_ASCII));

        assertEquals(2, frames.size());
        assertEquals("C3/02", frames.get(0).getCommandTypeHex() + "/" + frames.get(0).getCommandSubTypeHex());
        assertEquals("C5/02", frames.get(1).getCommandTypeHex() + "/" + frames.get(1).getCommandSubTypeHex());
    }

    @Test
    void singleFrameApiShouldRejectConcatenatedPayloadInsteadOfDroppingSecondFrame() {
        byte[] first = LklGatewayMqttFrameCodec.buildUplink(MAC, COMMAND_ID, 9L, 0xC3, 0x02, new byte[0]);
        byte[] second = LklGatewayMqttFrameCodec.buildUplink(MAC, COMMAND_ID, 9L, 0xC5, 0x02, new byte[0]);
        byte[] payload = new byte[first.length + second.length];
        System.arraycopy(first, 0, payload, 0, first.length);
        System.arraycopy(second, 0, payload, first.length, second.length);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> LklGatewayMqttFrameCodec.parseUplinkPayload(payload));
        assertTrue(ex.getMessage().contains("包含2个连续上行帧"));
    }

    @Test
    void shouldExplainWrongCompactCommandLayout() {
        String wrong = "519B443D6E00966A89674AF001076E65786C6F6B6F";

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> LklGatewayMqttFrameCodec.parseUplinkPayload(
                        wrong.getBytes(StandardCharsets.US_ASCII)));

        assertTrue(ex.getMessage().contains("ASCII HEX文本"));
        assertTrue(ex.getMessage().contains("错误的上行短帧"));
        assertTrue(ex.getMessage().contains("logId(4B)"));
    }

    @Test
    void shouldExplainLegacyThreeByteLogIdLayout() {
        String oldFrame = "519B443D6E00966A89674A000001C3020AF001076E65786C6F6B6F";

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> LklGatewayMqttFrameCodec.parseUplink(
                        LklHexUtils.fromHex(oldFrame)));

        assertTrue(ex.getMessage().contains("旧版3字节logId"));
        assertTrue(ex.getMessage().contains("15/16/17"));
    }

    @Test
    void shouldAcceptFullUnsignedFourByteIdRange() {
        byte[] downlink = LklGatewayMqttFrameCodec.buildDownlink(
                MAC, 0xFFFFFFFFL, 0xF1, 0x01, new byte[0]);
        byte[] uplink = LklGatewayMqttFrameCodec.buildUplink(
                MAC, 0xFFFFFFFFL, 0xFFFFFFFFL, 0xC1, 0x01, new byte[0]);

        assertEquals(0xFFFFFFFFL,
                LklGatewayMqttFrameCodec.parseDownlink(downlink).getCommandId());
        assertEquals(0xFFFFFFFFL,
                LklGatewayMqttFrameCodec.parseUplink(uplink).getLogId());

        assertThrows(IllegalArgumentException.class, () ->
                LklGatewayMqttFrameCodec.buildDownlink(
                        MAC, 0x100000000L, 0xF1, 0x01, new byte[0]));
        assertThrows(IllegalArgumentException.class, () ->
                LklGatewayMqttFrameCodec.buildUplink(
                        MAC, 0, 0x100000000L, 0xC1, 0x01, new byte[0]));
    }

    @Test
    void shouldNotMisclassifyValidFrameWhoseUtcLooksLikeCompactCommand() {
        byte[] payload = LklGatewayMqttFrameCodec.buildUplink(
                MAC, 0xF0010700L, 1, 0xC1, 0x01, new byte[0]);

        LklGatewayMqttFrame frame = LklGatewayMqttFrameCodec.parseUplink(payload);

        assertEquals(0xF0010700L, frame.getUtcSeconds());
        assertEquals(0, frame.getContentLength());
    }
    @Test
    void fallbackCommandIdShouldNotCollideInBurst() {
        java.util.Set<Long> ids = new java.util.HashSet<>();
        for (int i = 0; i < 10_000; i++) {
            assertTrue(ids.add(LklGatewayMqttFrameCodec.currentCommandId()),
                    "fallback commandId should be unique in local burst");
        }
    }

}
