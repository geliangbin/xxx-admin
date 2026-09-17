package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class UplinkEventContextSensitiveViewTest {

    @Test
    void persistenceKeepsWifiPasswordButSafeLogMasksIt() {
        UplinkEventContext context = new UplinkEventContext();
        context.setLogType(0xC3);
        context.setLogSubType(0x02);
        context.setLogTypeHex("C3");
        context.setLogSubTypeHex("02");
        context.setContentHex("F002083132333435363738");
        context.setRawPayloadHex("51789F3800000C000000016AAB5FA5C3020BF002083132333435363738");

        Map<String, Object> configuration = new LinkedHashMap<>();
        configuration.put("configType", "F0");
        configuration.put("configSubType", "02");
        configuration.put("wifiPassword", "12345678");
        configuration.put("decodedValue", "12345678");
        configuration.put("valueHex", "3132333435363738");
        configuration.put("sensitive", true);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("configuration", configuration);
        context.setPayload(payload);

        String persistence = String.valueOf(context.toPersistenceMap());
        String safe = String.valueOf(context.toSafeLogMap());
        assertTrue(persistence.contains("12345678"));
        assertTrue(persistence.contains("3132333435363738"));
        assertFalse(safe.contains("12345678"));
        assertFalse(safe.contains("3132333435363738"));
        assertTrue(safe.contains("REDACTED"));
    }
}
