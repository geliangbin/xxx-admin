package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LklGatewayDownlinkContentParserTest {

    private static final String GATEWAY_MAC = "9B443D6E0096";
    private static final long COMMAND_ID = 0x6A8D178AL;

    @Test
    void shouldDecodeF004LockSlotAndMac() {
        LklGatewayDownlinkContentParser.DecodedContent decoded =
                LklGatewayDownlinkContentParser.parse(
                        0xF0, 0x04, LklHexUtils.fromHex("01EE13BCE17727"));

        assertEquals("配置BLE直连门锁（F00401）", decoded.getCommandName());
        assertEquals("配置类型指令", decoded.getCategory());
        assertEquals(1, decoded.getFields().get("slotIndex"));
        assertEquals("01", decoded.getFields().get("slotHex"));
        assertEquals("EE13BCE17727", decoded.getFields().get("childMac"));
        assertTrue(decoded.getWarnings().isEmpty());
    }

    @Test
    void shouldDecodeTwentiethF004LockSlot() {
        LklGatewayDownlinkContentParser.DecodedContent decoded =
                LklGatewayDownlinkContentParser.parse(
                        0xF0, 0x04, LklHexUtils.fromHex("14EE13BCE17727"));

        assertEquals("配置BLE直连门锁（F00414）", decoded.getCommandName());
        assertEquals(20, decoded.getFields().get("slotIndex"));
        assertEquals("14", decoded.getFields().get("slotHex"));
        assertEquals("EE13BCE17727", decoded.getFields().get("childMac"));
    }

    @Test
    void shouldDecodeF004ZeroMarkerPlusRealMacAsUnbind() {
        LklGatewayDownlinkContentParser.DecodedContent decoded =
                LklGatewayDownlinkContentParser.parse(
                        0xF0, 0x04, LklHexUtils.fromHex("00EE13BCE17727"));

        assertEquals("解绑BLE直连门锁（F00400）", decoded.getCommandName());
        assertEquals(0, decoded.getFields().get("operationMarker"));
        assertEquals("00", decoded.getFields().get("operationMarkerHex"));
        assertEquals("EE13BCE17727", decoded.getFields().get("childMac"));
        assertEquals(Boolean.TRUE, decoded.getFields().get("unbind"));
        assertTrue(decoded.getWarnings().isEmpty());
    }

    @Test
    void shouldKeepLegacySlotPlusFfForLogCompatibilityButWarn() {
        LklGatewayDownlinkContentParser.DecodedContent decoded =
                LklGatewayDownlinkContentParser.parse(
                        0xF0, 0x04, LklHexUtils.fromHex("03FFFFFFFFFFFF"));

        assertEquals("旧版清槽报文（F00403）", decoded.getCommandName());
        assertEquals(3, decoded.getFields().get("slotIndex"));
        assertEquals("FFFFFFFFFFFF", decoded.getFields().get("childMac"));
        assertEquals(Boolean.TRUE, decoded.getFields().get("legacyClearSlot"));
        assertFalse(decoded.getWarnings().isEmpty());
    }

    @Test
    void shouldBuildCompleteStructuredLogForProvidedFrame() {
        byte[] payload = LklGatewayMqttFrameCodec.buildDownlink(
                GATEWAY_MAC, COMMAND_ID, 0xF0, 0x04,
                LklHexUtils.fromHex("01EE13BCE17727"));
        LklGatewayMqttFrame frame = LklGatewayMqttFrameCodec.parseDownlink(payload);

        DownlinkCommandContext context = DownlinkCommandContext.from(
                "sys/e6cf1296/9B443D6E0096/thing/service", frame);
        context.setQos(1);
        context.setRetained(false);
        context.setMqttProtocol("MQTT_5_0");
        Map<String, Object> log = context.toLogMap();

        assertEquals("0x50", log.get("frameHead"));
        assertEquals(1787631498L, log.get("commandId"));
        assertEquals("0x6A8D178A", log.get("commandIdHex"));
        assertEquals("opaque-uint32-correlation-id", log.get("commandIdSemantics"));
        assertEquals("0xF0", log.get("cmdType"));
        assertEquals("0x04", log.get("cmdSubType"));
        assertEquals("配置BLE直连门锁（F00401）", log.get("commandName"));
        assertEquals(7, log.get("declaredContentLength"));
        assertEquals(7, log.get("actualContentLength"));
        assertEquals(21, log.get("payloadBytes"));
        assertEquals(Boolean.TRUE, log.get("payloadLengthMatched"));
        assertEquals(Boolean.FALSE, log.get("downlinkTrailerPresent"));
        assertTrue(String.valueOf(log.get("frameLayout")).contains("content=01EE13BCE17727(7B)"));
    }

    @Test
    void shouldUseCoreFrameOnlyWithoutLegacyTrailer() {
        byte[] payload = LklGatewayMqttFrameCodec.buildDownlink(
                GATEWAY_MAC, COMMAND_ID, 0xF0, 0x01,
                "nexloko".getBytes(StandardCharsets.UTF_8));
        DownlinkCommandContext context = DownlinkCommandContext.from(
                "sys/e6cf1296/9B443D6E0096/thing/service",
                LklGatewayMqttFrameCodec.parseDownlink(payload));

        assertFalse(context.getDownlinkTrailerPresent());
        assertNull(context.getCheckPasswordHex());
        assertNull(context.getChecksumHex());
        assertEquals(0, context.getTrailerBytes());
        assertEquals(21, context.getPayloadBytes());
        assertTrue(context.getPayloadLengthMatched());
    }

    @Test
    void shouldMarkSecretCommandAndPreserveUnknownCommand() {
        LklGatewayDownlinkContentParser.DecodedContent password =
                LklGatewayDownlinkContentParser.parse(
                        0xF0, 0x02, "12345678".getBytes(StandardCharsets.UTF_8));
        assertEquals(Boolean.TRUE, password.getFields().get("sensitive"));
        assertEquals("<WIFI密码已脱敏>", password.getFields().get("decodedValue"));
        assertEquals("<REDACTED>", password.getFields().get("contentHex"));

        LklGatewayDownlinkContentParser.DecodedContent unknown =
                LklGatewayDownlinkContentParser.parse(0xAA, 0x55, LklHexUtils.fromHex("010203"));
        assertEquals("未知下行指令", unknown.getCommandName());
        assertEquals(Boolean.FALSE, unknown.getFields().get("recognized"));
        assertFalse(unknown.getFields().isEmpty());
        assertEquals("010203", unknown.getFields().get("contentHex"));
    }
    @Test
    void shouldDecodeDocumentedF108VoiceAndF109OtaVersion() {
        LklGatewayDownlinkContentParser.DecodedContent voice =
                LklGatewayDownlinkContentParser.parse(0xF1, 0x08, new byte[]{0x05});
        assertEquals("播报语音内容", voice.getCommandName());
        assertEquals(5, voice.getFields().get("voiceIndex"));

        LklGatewayDownlinkContentParser.DecodedContent ota =
                LklGatewayDownlinkContentParser.parse(0xF1, 0x09, new byte[]{0x25});
        assertEquals("WIFI固件升级到指定版本", ota.getCommandName());
        assertEquals(0x25, ota.getFields().get("targetProtocolVersionByte"));
        assertEquals("25", ota.getFields().get("targetProtocolVersionHex"));
        assertEquals(0x25, ota.getFields().get("targetFirmwareVersionByte"));
        assertEquals("25", ota.getFields().get("targetFirmwareVersionHex"));
        assertTrue(ota.getWarnings().isEmpty());
    }

}
