package com.nexloko.lkl.module.hotel.service.iot.gatewaylog;

import com.nexloko.lkl.module.hotel.dal.mongo.gatewaylog.GatewayLogRepository;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/** Audit must stay enabled for all supported profiles, even with a stale external false. */
class GatewayLogCaptureServiceConfigurationTest {

    @Test
    void forcesAuditOnWhenExternalConfigurationDisablesIt() {
        for (String profile : new String[] {"dev", "test", "prod"}) {
            MockEnvironment environment = new MockEnvironment();
            environment.setActiveProfiles(profile);
            GatewayLogCaptureService service = new GatewayLogCaptureService(mock(GatewayLogRepository.class), environment);
            ReflectionTestUtils.setField(service, "enabled", false);
            service.logAuditConfiguration();
            Map<String, Object> status = service.diagnostic();
            assertEquals(profile, status.get("environment"));
            assertEquals("iot_gateway_logs", status.get("databaseCollection"));
            assertTrue((Boolean) status.get("enabled"));
            assertFalse((Boolean) status.get("configuredEnabled"));
            assertTrue((Boolean) status.get("configurationOverridden"));
        }
    }

    @Test
    void retainsAuditOnWhenCorrectlyConfigured() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("test", "factory-local");
        GatewayLogCaptureService service = new GatewayLogCaptureService(mock(GatewayLogRepository.class), environment);
        ReflectionTestUtils.setField(service, "enabled", true);
        service.logAuditConfiguration();
        Map<String, Object> status = service.diagnostic();
        assertEquals("test", status.get("environment"));
        assertTrue((Boolean) status.get("enabled"));
        assertTrue((Boolean) status.get("configuredEnabled"));
        assertFalse((Boolean) status.get("configurationOverridden"));
    }
}
