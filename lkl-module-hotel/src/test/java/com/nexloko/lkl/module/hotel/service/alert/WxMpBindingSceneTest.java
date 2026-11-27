package com.nexloko.lkl.module.hotel.service.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexloko.lkl.framework.common.enums.CommonStatusEnum;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxBindQrCreateReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.WxBindQrCodeDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.WxBindQrCodeMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.service.alert.FlyRoomProperties.Environment;
import com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO;
import com.nexloko.lkl.module.system.dal.mysql.user.AdminUserMapper;
import me.chanjar.weixin.mp.api.WxMpQrcodeService;
import me.chanjar.weixin.mp.api.WxMpService;
import me.chanjar.weixin.mp.bean.result.WxMpQrCodeTicket;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.WX_BIND_QR_CALLBACK_NOT_ACTIVE;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.WX_BIND_QR_RELAY_NOT_CONFIGURED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WxMpBindingSceneTest {

    private static final long STORE_ID = 101L;
    private static final long USER_ID = 202L;
    private static final String PHONE = "10000000000";
    private static final String TICKET = "test-ticket";
    private static final String QR_URL = "https://example.invalid/qr";

    private final WxMpService wxMpService = mock(WxMpService.class);
    private final WxMpQrcodeService qrcodeService = mock(WxMpQrcodeService.class);
    private final FlyRoomAccessGuard accessGuard = mock(FlyRoomAccessGuard.class);
    private final StoreMapper storeMapper = mock(StoreMapper.class);
    private final AdminUserMapper adminUserMapper = mock(AdminUserMapper.class);
    private final WxBindQrCodeMapper qrCodeMapper = mock(WxBindQrCodeMapper.class);
    private final FlyRoomProperties properties = new FlyRoomProperties();
    private final WxOfficialAccountServiceImpl service = new WxOfficialAccountServiceImpl();

    @BeforeEach
    void setUp() {
        var callback = properties.getWxCallback();
        callback.getUrls().put(Environment.PROD, "https://prod.example.invalid/admin-api/mp/open/portal");
        callback.getUrls().put(Environment.TEST, "https://example.invalid/admin-api/mp/open/portal/relay");
        callback.getFallbackReceivers().put(Environment.DEV, Environment.TEST);
        callback.setSigningKey("dummy-test-signing-key-32-bytes-minimum");
        ReflectionTestUtils.setField(service, "wxMpService", wxMpService);
        ReflectionTestUtils.setField(service, "flyRoomAccessGuard", accessGuard);
        ReflectionTestUtils.setField(service, "storeMapper", storeMapper);
        ReflectionTestUtils.setField(service, "adminUserMapper", adminUserMapper);
        ReflectionTestUtils.setField(service, "wxBindQrCodeMapper", qrCodeMapper);
        ReflectionTestUtils.setField(service, "flyRoomProperties", properties);
    }

    @ParameterizedTest
    @CsvSource({"DEV, D_", "TEST, T_", "PROD, ''"})
    void createsAndStoresTheQrSceneForTheCurrentProfile(Environment environment, String prefix) throws Exception {
        configureProfile(environment, true);

        AdminUserDO user = new AdminUserDO();
        user.setId(USER_ID);
        user.setMobile(PHONE);
        user.setStatus(CommonStatusEnum.ENABLE.getStatus());
        when(adminUserMapper.selectById(USER_ID)).thenReturn(user);

        StoreDO store = new StoreDO();
        store.setId(STORE_ID);
        store.setName("Test store");
        when(storeMapper.selectByIdAndDeletedFalse(STORE_ID)).thenReturn(store);

        WxMpQrCodeTicket ticket = new WxMpQrCodeTicket();
        ticket.setTicket(TICKET);
        when(wxMpService.getQrcodeService()).thenReturn(qrcodeService);
        when(qrcodeService.qrCodeCreateTmpTicket(anyString(), eq(7_200))).thenReturn(ticket);
        when(qrcodeService.qrCodePictureUrl(TICKET)).thenReturn(QR_URL);

        WxBindQrCodeDO result = service.createBindQrCode(bindingRequest());

        assertTrue(result.getSceneStr().matches(prefix + "B101_202_[0-9a-f]{8}"));
        assertEquals(TICKET, result.getTicket());
        assertEquals(QR_URL, result.getQrUrl());
        verify(accessGuard).assertQrIssuer(STORE_ID, USER_ID);
        verify(qrcodeService).qrCodeCreateTmpTicket(result.getSceneStr(), 7_200);
        verify(qrCodeMapper).insert(result);
    }

    @Test
    void disabledQrBindingDoesNotCallWeChatOrStoreARecord() {
        configureProfile(Environment.TEST, false);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.createBindQrCode(bindingRequest()));

        assertEquals(WX_BIND_QR_CALLBACK_NOT_ACTIVE.getCode(), exception.getCode());
        verifyNoInteractions(wxMpService, qrcodeService, qrCodeMapper);
    }

    @Test
    void missingRelayRouteDoesNotCallWeChatOrStoreARecord() {
        properties.getWxCallback().getUrls().remove(Environment.TEST);
        configureProfile(Environment.DEV, true);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.createBindQrCode(bindingRequest()));

        assertEquals(WX_BIND_QR_RELAY_NOT_CONFIGURED.getCode(), exception.getCode());
        verifyNoInteractions(wxMpService, qrcodeService, qrCodeMapper);
    }

    private void configureProfile(Environment environment, boolean enabled) {
        properties.setWxBindQrcodeEnabled(enabled);
        properties.getWxCallback().setEnvironment(environment);
        var relay = new WxMpCallbackRelay(new ObjectMapper(), properties);
        ReflectionTestUtils.setField(service, "wxMpCallbackRelay", relay);
    }

    private WxBindQrCreateReqVO bindingRequest() {
        var request = new WxBindQrCreateReqVO();
        request.setStoreId(STORE_ID);
        request.setUserId(USER_ID);
        request.setPhone(PHONE);
        return request;
    }
}
