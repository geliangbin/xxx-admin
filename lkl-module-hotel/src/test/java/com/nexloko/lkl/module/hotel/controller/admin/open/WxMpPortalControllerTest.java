package com.nexloko.lkl.module.hotel.controller.admin.open;

import com.nexloko.lkl.module.hotel.service.alert.WxOfficialAccountService;
import me.chanjar.weixin.mp.api.WxMpService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class WxMpPortalControllerTest {
    private final WxMpPortalController controller = new WxMpPortalController();
    private WxMpService wxMpService;
    private WxOfficialAccountService officialService;

    @BeforeEach
    void setUp() {
        wxMpService = mock(WxMpService.class);
        officialService = mock(WxOfficialAccountService.class);
        ReflectionTestUtils.setField(controller, "wxMpService", wxMpService);
        ReflectionTestUtils.setField(controller, "wxOfficialAccountService", officialService);
    }

    @Test
    void getShouldReturnOriginalEchoOnValidSignature() {
        when(wxMpService.checkSignature("123", "456", "sig")).thenReturn(true);
        ResponseEntity<String> response = controller.authGet("sig", "123", "456", "echo-raw");
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("echo-raw", response.getBody());
        assertEquals("20261106-callback-v2", response.getHeaders().getFirst("X-Nexloko-Wx-Callback-Revision"));
    }

    @Test
    void getShouldRespondPlain400WhenWechatParametersAreIncomplete() {
        ResponseEntity<String> response = controller.authGet(null, "123", "456", "echo");
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("missing required parameters", response.getBody());
        assertEquals("20261106-callback-v2", response.getHeaders().getFirst("X-Nexloko-Wx-Callback-Revision"));
        verifyNoInteractions(wxMpService, officialService);
    }

    @Test
    void getShouldSetNoStoreAndKeepExactEchoString() {
        when(wxMpService.checkSignature("123", "456", "sig")).thenReturn(true);
        String echo = "echo+special/=中文";
        ResponseEntity<String> response = controller.authGet("sig", "123", "456", echo);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(echo, response.getBody());
        assertEquals("no-store", response.getHeaders().getFirst("Cache-Control"));
    }

    @Test
    void getShouldRejectIncorrectSignature() {
        when(wxMpService.checkSignature(anyString(), anyString(), anyString())).thenReturn(false);
        assertEquals(HttpStatus.FORBIDDEN, controller.authGet("bad", "123", "456", "echo").getStatusCode());
    }

    @Test
    void postShouldProcessSubscribeThenAckPlainText() {
        when(wxMpService.checkSignature("123", "456", "sig")).thenReturn(true);
        String xml = "<xml><ToUserName><![CDATA[gh_1]]></ToUserName>"
                + "<FromUserName><![CDATA[openid_1]]></FromUserName><CreateTime>123</CreateTime>"
                + "<MsgType><![CDATA[event]]></MsgType><Event><![CDATA[subscribe]]></Event>"
                + "<EventKey><![CDATA[qrscene_store_1]]></EventKey></xml>";
        ResponseEntity<String> response = controller.post(xml, "sig", "123", "456", null, null);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("success", response.getBody());
        assertEquals("20261106-callback-v2", response.getHeaders().getFirst("X-Nexloko-Wx-Callback-Revision"));
        verify(officialService).handleSubscribeOrScan("openid_1", "qrscene_store_1");
    }

    @Test
    void postMustNotAcknowledgeDatabaseFailures() {
        when(wxMpService.checkSignature("123", "456", "sig")).thenReturn(true);
        String xml = "<xml><FromUserName><![CDATA[openid_1]]></FromUserName>"
                + "<MsgType><![CDATA[event]]></MsgType><Event><![CDATA[SCAN]]></Event>"
                + "<EventKey><![CDATA[store_1]]></EventKey></xml>";
        when(officialService.handleSubscribeOrScan(anyString(), anyString())).thenThrow(new RuntimeException("DB failed"));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR,
                controller.post(xml, "sig", "123", "456", null, null).getStatusCode());
    }

    @Test
    void postShouldRejectMissingEncryptedSignature() {
        when(wxMpService.checkSignature("123", "456", "sig")).thenReturn(true);
        assertEquals(HttpStatus.BAD_REQUEST,
                controller.post("<xml><Encrypt>x</Encrypt></xml>", "sig", "123", "456", "aes", null).getStatusCode());
        verifyNoInteractions(officialService);
    }
}
