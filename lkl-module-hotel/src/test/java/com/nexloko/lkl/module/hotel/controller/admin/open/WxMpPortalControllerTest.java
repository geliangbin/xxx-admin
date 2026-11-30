package com.nexloko.lkl.module.hotel.controller.admin.open;

import com.nexloko.lkl.module.hotel.service.alert.FlyRoomProperties.Environment;
import com.nexloko.lkl.module.hotel.service.alert.WxMpCallbackRelay;
import com.nexloko.lkl.module.hotel.service.alert.WxMpCallbackRelay.RelayEvent;
import com.nexloko.lkl.module.hotel.service.alert.WxOfficialAccountService;
import me.chanjar.weixin.mp.api.WxMpService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WxMpPortalControllerTest {

    private static final String OPEN_ID = "fake-open-id";
    private static final String TEST_SCENE = "T_B1_2_aabbccdd";
    private static final String DEV_SCENE = "D_B1_2_aabbccdd";
    private static final String RELAY_AUTH = "fake-relay-authorization";
    private static final String SIGNATURE = "fake-signature";
    private static final String TIMESTAMP = "1760000000";
    private static final long EVENT_TIME = 1759999999L;
    private static final String NONCE = "fake-nonce";

    private final WxMpService wxMpService = mock(WxMpService.class);
    private final WxOfficialAccountService bindingService = mock(WxOfficialAccountService.class);
    private final WxMpCallbackRelay relay = mock(WxMpCallbackRelay.class);
    private final WxMpPortalController controller = new WxMpPortalController();

    @BeforeEach
    void configureController() {
        ReflectionTestUtils.setField(controller, "wxMpService", wxMpService);
        ReflectionTestUtils.setField(controller, "wxOfficialAccountService", bindingService);
        ReflectionTestUtils.setField(controller, "wxMpCallbackRelay", relay);
        when(relay.isPrimary()).thenReturn(true);
        when(wxMpService.checkSignature(TIMESTAMP, NONCE, SIGNATURE)).thenReturn(true);
    }

    @ParameterizedTest
    @CsvSource({
            "SCAN, B1_2_aabbccdd",
            "subscribe, qrscene_P_B1_2_aabbccdd",
            "SCAN, T_campaign_other",
            "subscribe, qrscene_D_campaign_other"
    })
    void primaryProcessesProductionScenesLocally(String event, String eventKey) {
        assertSuccess(post(event, eventKey));

        verify(bindingService).handleSubscribeOrScan(OPEN_ID, eventKey, EVENT_TIME);
        verify(relay, never()).forward(any(), any());
    }

    @ParameterizedTest
    @CsvSource({
            "TEST, SCAN, T_B1_2_aabbccdd",
            "TEST, subscribe, qrscene_T_B1_2_aabbccdd",
            "DEV, SCAN, D_B1_2_aabbccdd",
            "DEV, subscribe, qrscene_D_B1_2_aabbccdd"
    })
    void primaryForwardsMatchingEnvironmentWithoutWritingLocally(Environment target, String event, String eventKey) {
        assertSuccess(post(event, eventKey));

        verify(relay).forward(target, new RelayEvent(event, OPEN_ID, eventKey, EVENT_TIME));
        verifyNoInteractions(bindingService);
    }

    @Test
    void primaryKeepsUnscopedSubscriptionEventsLocal() {
        assertSuccess(post("subscribe", null));
        assertSuccess(post("unsubscribe", null));

        verify(bindingService).handleSubscribeOrScan(OPEN_ID, null, EVENT_TIME);
        verify(bindingService).markUnsubscribe(OPEN_ID);
        verify(relay, never()).forward(any(), any());
    }

    @Test
    void primaryRejectsInvalidWechatSignatureBeforeForwarding() {
        when(wxMpService.checkSignature(TIMESTAMP, NONCE, SIGNATURE)).thenReturn(false);

        assertEquals(HttpStatus.FORBIDDEN, post("SCAN", TEST_SCENE).getStatusCode());
        verify(relay, never()).forward(any(), any());
        verifyNoInteractions(bindingService);
    }

    @ParameterizedTest
    @CsvSource({"TEST, T_B1_2_aabbccdd", "DEV, D_B1_2_aabbccdd"})
    void primaryReturnsFailureWhenReceiverDoesNotAcknowledge(Environment target, String eventKey) {
        RelayEvent event = new RelayEvent("SCAN", OPEN_ID, eventKey, EVENT_TIME);
        doThrow(new IllegalStateException("relay unavailable")).when(relay).forward(target, event);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, post(event.event(), event.eventKey()).getStatusCode());
        verifyNoInteractions(bindingService);
    }

    @ParameterizedTest
    @EnumSource(value = Environment.class, names = {"TEST", "DEV"})
    void receiverRejectsDirectWechatCallbacks(Environment receiver) {
        configureRelayReceiver(receiver);

        assertEquals(HttpStatus.FORBIDDEN, post("SCAN", TEST_SCENE).getStatusCode());
        verifyNoInteractions(wxMpService, bindingService);
    }

    @Test
    void relayRejectsInvalidAuthorizationBeforeProcessing() {
        configureRelayReceiver(Environment.TEST);

        assertEquals(HttpStatus.FORBIDDEN,
                controller.relay("invalid-auth", new RelayEvent("SCAN", OPEN_ID, TEST_SCENE)).getStatusCode());
        verifyNoInteractions(bindingService);
    }

    @ParameterizedTest
    @CsvSource({"TEST, qrscene_T_B1_2_aabbccdd", "DEV, qrscene_D_B1_2_aabbccdd"})
    void relayProcessesAuthorizedSceneForItsEnvironment(Environment receiver, String eventKey) {
        configureRelayReceiver(receiver);
        RelayEvent event = new RelayEvent("subscribe", OPEN_ID, eventKey, EVENT_TIME);
        when(relay.acceptsRelay(RELAY_AUTH, event)).thenReturn(true);

        assertSuccess(controller.relay(RELAY_AUTH, event));
        verify(bindingService).handleSubscribeOrScan(OPEN_ID, eventKey, EVENT_TIME);
    }

    @Test
    void testReceiverProcessesAuthorizedDevelopmentSceneWhenFallbackIsEnabled() {
        configureRelayReceiver(Environment.TEST);
        RelayEvent event = new RelayEvent("SCAN", OPEN_ID, DEV_SCENE);
        when(relay.acceptsRelay(RELAY_AUTH, event)).thenReturn(true);
        when(relay.canReceive(Environment.DEV)).thenReturn(true);

        assertSuccess(controller.relay(RELAY_AUTH, event));
        verify(bindingService).handleSubscribeOrScan(OPEN_ID, DEV_SCENE, null);
    }

    @ParameterizedTest
    @CsvSource({"TEST, D_B1_2_aabbccdd", "DEV, T_B1_2_aabbccdd", "TEST, B1_2_aabbccdd", "DEV, B1_2_aabbccdd"})
    void relayRejectsAuthorizedSceneForAnotherEnvironment(Environment receiver, String eventKey) {
        configureRelayReceiver(receiver);
        RelayEvent event = new RelayEvent("SCAN", OPEN_ID, eventKey, EVENT_TIME);
        when(relay.acceptsRelay(RELAY_AUTH, event)).thenReturn(true);

        assertEquals(HttpStatus.BAD_REQUEST, controller.relay(RELAY_AUTH, event).getStatusCode());
        verifyNoInteractions(bindingService);
    }

    @Test
    void primaryRejectsRelayRequests() {
        assertEquals(HttpStatus.FORBIDDEN,
                controller.relay(RELAY_AUTH, new RelayEvent("SCAN", OPEN_ID, DEV_SCENE)).getStatusCode());
        verifyNoInteractions(bindingService);
    }

    private void configureRelayReceiver(Environment receiver) {
        when(relay.isPrimary()).thenReturn(false);
        when(relay.canReceive(receiver)).thenReturn(true);
    }

    private ResponseEntity<String> post(String event, String eventKey) {
        String eventKeyXml = eventKey == null ? "" : "<EventKey><![CDATA[" + eventKey + "]]></EventKey>";
        String body = """
                <xml>
                  <ToUserName><![CDATA[fake-official-account]]></ToUserName>
                  <FromUserName><![CDATA[%s]]></FromUserName>
                  <CreateTime>%d</CreateTime>
                  <MsgType><![CDATA[event]]></MsgType>
                  <Event><![CDATA[%s]]></Event>
                  %s
                </xml>
                """.formatted(OPEN_ID, EVENT_TIME, event, eventKeyXml);
        return controller.post(body, SIGNATURE, TIMESTAMP, NONCE, null, null);
    }

    private static void assertSuccess(ResponseEntity<String> response) {
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("success", response.getBody());
    }
}
