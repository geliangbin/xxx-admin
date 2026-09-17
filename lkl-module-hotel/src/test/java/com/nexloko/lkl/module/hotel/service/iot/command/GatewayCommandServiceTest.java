package com.nexloko.lkl.module.hotel.service.iot.command;

import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.service.selfiot.impl.SelfIotGatewayDispatchProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GatewayCommandServiceTest {

    private static final String GATEWAY = "ED9DB319AEFE";
    private static final String LOCK = "EE13BCE17727";
    private static final long COMMAND_ID = 0x12345678L;

    @Mock
    private GatewayCommandIdGenerator commandIdGenerator;
    @Mock
    private SelfIotCommandRecordService commandRecordService;

    private GatewayCommandService service;

    @BeforeEach
    void setUp() {
        SelfIotGatewayDispatchProperties properties = new SelfIotGatewayDispatchProperties();
        properties.setChannel("mqtt");
        service = new GatewayCommandService(commandIdGenerator, commandRecordService, properties);
        when(commandRecordService.createAndDispatch(any(SelfIotCommandDO.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void dynamicSubmissionShouldBuildFrameAndPersistThroughCommonRecordService() {
        when(commandIdGenerator.next(GATEWAY)).thenReturn(COMMAND_ID);

        GatewayDynamicCommandRequest request = new GatewayDynamicCommandRequest();
        request.setGatewayMac(GATEWAY);
        request.setDeviceId(100L);
        request.setDeviceMac(GATEWAY);
        request.setGatewayDeviceId(100L);
        request.setCmdTypeHex("F1");
        request.setCmdSubTypeHex("09");
        request.setContentHex("25");
        request.setCommandType("ota");
        request.setCommandName("网关OTA");
        request.setAction("upgrade");
        request.setSourceType(CommandAckPolicyResolver.SOURCE_BUSINESS);
        request.setExpireSeconds(60);

        GatewayDynamicCommandResult result = service.submitDynamic(request);

        LklGatewayMqttFrame frame = result.getFrame();
        assertEquals(GATEWAY, frame.getGatewayMac());
        assertEquals(COMMAND_ID, frame.getCommandId());
        assertEquals("F1", frame.getCommandTypeHex());
        assertEquals("09", frame.getCommandSubTypeHex());
        assertEquals("25", frame.getContentHex());
        assertSame(result.getCommand(), result.getPersistedCommand());
        assertEquals(COMMAND_ID, result.getCommand().getProtocolCommandId());
        assertEquals("ota", result.getCommand().getCommandType());
        assertTrue(result.getCommand().getPayloadJson().contains("frameHex"));
        verify(commandRecordService).createAndDispatch(result.getCommand());
    }


    @Test
    void f10aShouldOverrideStaleClientUtcWithCurrentServerUtc() {
        doNothing().when(commandIdGenerator).assertAvailable(GATEWAY, COMMAND_ID);

        GatewayDynamicCommandRequest request = new GatewayDynamicCommandRequest();
        request.setGatewayMac(GATEWAY);
        request.setDeviceId(100L);
        request.setDeviceMac(GATEWAY);
        request.setGatewayDeviceId(100L);
        request.setCommandId(COMMAND_ID);
        request.setCmdTypeHex("F1");
        request.setCmdSubTypeHex("0A");
        request.setContentHex("00000001"); // 模拟浏览器停留后遗留的旧时间
        request.setCommandType("mqtt_dynamic");
        request.setCommandName("UTC对时");
        request.setAction("mqtt_dynamic");
        request.setSourceType(CommandAckPolicyResolver.SOURCE_DEBUG);

        long before = Instant.now().getEpochSecond();
        GatewayDynamicCommandResult result = service.submitDynamic(request);
        long after = Instant.now().getEpochSecond();

        long actualUtc = Long.parseUnsignedLong(result.getFrame().getContentHex(), 16);
        assertTrue(actualUtc >= before && actualUtc <= after);
        assertNotEquals("00000001", result.getFrame().getContentHex());
        assertTrue(result.getCommand().getPayloadJson().contains("\"utcGeneratedByServer\":true"));
        assertTrue(result.getCommand().getPayloadJson().contains("\"utcSeconds\":" + actualUtc));
        verify(commandIdGenerator).assertAvailable(GATEWAY, COMMAND_ID);
        verify(commandRecordService).createAndDispatch(result.getCommand());
    }

    @Test
    void genericBusinessSubmissionShouldAllocateOnceAndPreflightMqttAction() {
        when(commandIdGenerator.next(GATEWAY)).thenReturn(COMMAND_ID);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("positionNo", 3);
        payload.put("childMac", LOCK);

        GatewayCommandRequest request = new GatewayCommandRequest();
        request.setGatewayMac(GATEWAY);
        request.setGatewayDeviceId(10L);
        request.setDeviceId(20L);
        request.setDeviceMac(LOCK);
        request.setCommandType("config");
        request.setCommandName("绑定门锁");
        request.setAction("bind_child");
        request.setPayload(payload);
        request.setSourceType(CommandAckPolicyResolver.SOURCE_BUSINESS);
        request.setExpireSeconds(60);

        SelfIotCommandDO command = service.submit(request);

        assertEquals(COMMAND_ID, command.getProtocolCommandId());
        assertEquals(GATEWAY, command.getGatewayMac());
        assertEquals(LOCK, command.getDeviceMac());
        verify(commandIdGenerator).next(GATEWAY);
        verify(commandIdGenerator, never()).assertAvailable(GATEWAY, COMMAND_ID);
        verify(commandRecordService).createAndDispatch(command);
    }


    @Test
    void staleRawF10aFrameShouldBeRejectedInsteadOfSilentlySettingOldDeviceTime() {
        String staleRaw = "50" + GATEWAY + "12345678F10A0400000001";

        GatewayDynamicCommandRequest request = new GatewayDynamicCommandRequest();
        request.setGatewayMac(GATEWAY);
        request.setDeviceId(100L);
        request.setDeviceMac(GATEWAY);
        request.setGatewayDeviceId(100L);
        request.setPayloadHex(staleRaw);
        request.setCommandType("mqtt_dynamic");
        request.setCommandName("Raw UTC对时");
        request.setAction("mqtt_dynamic");
        request.setSourceType(CommandAckPolicyResolver.SOURCE_DEBUG);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> service.submitDynamic(request));
        assertTrue(error.getMessage().contains("UTC已过期"));
        verify(commandRecordService, never()).createAndDispatch(any(SelfIotCommandDO.class));
    }

    @Test
    void rawFrameSubmissionShouldReuseEmbeddedCommandIdWithoutGeneratingAnotherOne() {
        String raw = "50" + GATEWAY + "12345678F1090125";
        doNothing().when(commandIdGenerator).assertAvailable(GATEWAY, COMMAND_ID);

        GatewayDynamicCommandRequest request = new GatewayDynamicCommandRequest();
        request.setGatewayMac(GATEWAY);
        request.setDeviceId(100L);
        request.setDeviceMac(GATEWAY);
        request.setGatewayDeviceId(100L);
        request.setPayloadHex(raw);
        request.setCommandType("mqtt_dynamic");
        request.setCommandName("Raw调试");
        request.setAction("mqtt_dynamic");
        request.setSourceType(CommandAckPolicyResolver.SOURCE_DEBUG);

        GatewayDynamicCommandResult result = service.submitDynamic(request);

        assertEquals(COMMAND_ID, result.getFrame().getCommandId());
        verify(commandIdGenerator).assertAvailable(GATEWAY, COMMAND_ID);
        verify(commandIdGenerator, never()).next(GATEWAY);
    }
}
