package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LklGatewayUplinkContentParserTest {

    @Test
    void shouldParseGatewaySnapshot() {
        LklGatewayUplinkContentParser.DecodedContent decoded = parse(
                0xC1, 0x01, "9B443D6E009605AABBCCDDEEFF0310010101");

        assertEquals("5分钟事件包-网关", decoded.getEventName());
        assertEquals("9B443D6E0096", decoded.getFields().get("wifiMac"));
        assertEquals(1, decoded.getFields().get("configuredDirectDeviceCount"));
        assertTrue(decoded.getWarnings().isEmpty());
    }

    @Test
    void shouldParseUploadedF0WifiConfiguration() {
        LklGatewayUplinkContentParser.DecodedContent decoded = parse(
                0xC3, 0x02, "F001076E65786C6F6B6F");

        assertEquals("F001076E65786C6F6B6F", decoded.getFields().get("contentHex"));
        Map<?, ?> configuration = (Map<?, ?>) decoded.getFields().get("configuration");
        assertEquals("F0", configuration.get("configType"));
        assertEquals("01", configuration.get("configSubType"));
        assertEquals("6E65786C6F6B6F", configuration.get("valueHex"));
        assertEquals("nexloko", configuration.get("wifiName"));
    }

    @Test
    void shouldParseBroadcastBleAndBatchLogs() {
        LklGatewayUplinkContentParser.DecodedContent broadcast = parse(
                0xC3, 0x03, "EE13BCE17727C8000120");
        assertEquals(-56, broadcast.getFields().get("signalStrength"));
        assertEquals("000120", broadcast.getFields().get("broadcastHex"));

        LklGatewayUplinkContentParser.DecodedContent ble = parse(
                0xC5, 0x01, "F00401EE13BCE1772701");
        assertEquals(Boolean.TRUE, ble.getFields().get("connected"));
        assertEquals("EE13BCE17727", ble.getFields().get("childMac"));

        LklGatewayUplinkContentParser.DecodedContent batch = parse(
                0xCF, 0x01, "02C20104F2100101C5010AF00401EE13BCE1772701");
        assertEquals(2, batch.getFields().get("declaredLogCount"));
        assertEquals(2, batch.getFields().get("actualLogCount"));
        assertEquals(2, ((List<?>) batch.getFields().get("logs")).size());
        assertTrue(batch.getWarnings().isEmpty());
    }


    @Test
    void shouldParseDynamicF004SlotForC5ConnectAndDisconnect() {
        LklGatewayUplinkContentParser.DecodedContent connected = parse(
                0xC5, 0x01, "F00414EE13BCE1772701");
        assertEquals(20, connected.getFields().get("slotIndex"));
        assertEquals("14", connected.getFields().get("slotHex"));
        assertEquals("EE13BCE17727", connected.getFields().get("childMac"));
        assertEquals(Boolean.TRUE, connected.getFields().get("connected"));

        LklGatewayUplinkContentParser.DecodedContent disconnected = parse(
                0xC5, 0x02, "F00403EE13BCE1772700");
        assertEquals(3, disconnected.getFields().get("slotIndex"));
        assertEquals("EE13BCE17727", disconnected.getFields().get("childMac"));
        assertEquals(Boolean.FALSE, disconnected.getFields().get("connected"));
    }

    @Test
    void shouldTreatUndocumentedC208AsUnknown() {
        LklGatewayUplinkContentParser.DecodedContent decoded = parse(
                0xC2, 0x08, "F1010101");
        assertEquals("未知上行日志", decoded.getEventName());
        assertEquals(Boolean.FALSE, decoded.getFields().get("recognized"));
    }

    @Test
    void shouldParseF004ZeroMarkerConfigurationReadbackAsUnbindDiagnostic() {
        LklGatewayUplinkContentParser.DecodedContent decoded = parse(
                0xC3, 0x02, "F0040700EE13BCE17727");

        Map<?, ?> configuration = (Map<?, ?>) decoded.getFields().get("configuration");
        assertEquals(0, configuration.get("f004Marker"));
        assertEquals("00", configuration.get("f004MarkerHex"));
        assertEquals(Boolean.TRUE, configuration.get("unbind"));
        assertEquals("EE13BCE17727", configuration.get("childMac"));
        assertEquals("00=解绑/删除配置", configuration.get("markerInterpretation"));
    }

    @Test
    void shouldExposeWifiPasswordForC302DebugReadback() {
        LklGatewayUplinkContentParser.DecodedContent decoded = parse(
                0xC3, 0x02, "F002083132333435363738");
        assertEquals(Boolean.TRUE, decoded.getFields().get("sensitive"));
        // 顶层 contentHex 仍可由 UplinkEventContext 的 frame 字段保存；payload 内部保持敏感标记。
        assertFalse(decoded.getFields().containsKey("contentHex"));
        Map<?, ?> configuration = (Map<?, ?>) decoded.getFields().get("configuration");
        assertEquals(Boolean.TRUE, configuration.get("sensitive"));
        assertEquals("3132333435363738", configuration.get("valueHex"));
        assertEquals("12345678", configuration.get("wifiPassword"));
        assertEquals("12345678", configuration.get("decodedValue"));
    }

    @Test
    void shouldKeepF009KeyHidden() {
        LklGatewayUplinkContentParser.DecodedContent decoded = parse(
                0xC3, 0x02, "F00904A1A2A3A4");
        Map<?, ?> configuration = (Map<?, ?>) decoded.getFields().get("configuration");
        assertEquals(Boolean.TRUE, configuration.get("sensitive"));
        assertFalse(configuration.containsKey("valueHex"));
        assertEquals("读卡A密钥已隐藏", configuration.get("decodedValue"));
    }


    @Test
    void shouldTreatEmptyC302AsValidResponseWithoutParseWarning() {
        LklGatewayUplinkContentParser.DecodedContent decoded = parse(0xC3, 0x02, "");

        assertEquals(Boolean.FALSE, decoded.getFields().get("configurationValuePresent"));
        assertEquals(Boolean.TRUE, decoded.getFields().get("responseOnly"));
        assertTrue(decoded.getWarnings().isEmpty());
    }

    @Test
    void shouldPreserveUnknownLogContent() {
        LklGatewayUplinkContentParser.DecodedContent decoded = parse(0xAA, 0x55, "010203");

        assertEquals("未知上行日志", decoded.getEventName());
        assertEquals(Boolean.FALSE, decoded.getFields().get("recognized"));
        assertFalse(decoded.getFields().isEmpty());
        assertEquals("010203", decoded.getFields().get("contentHex"));
    }

    private static LklGatewayUplinkContentParser.DecodedContent parse(int type, int subType, String contentHex) {
        return LklGatewayUplinkContentParser.parse(type, subType, LklHexUtils.fromHex(contentHex));
    }
}
