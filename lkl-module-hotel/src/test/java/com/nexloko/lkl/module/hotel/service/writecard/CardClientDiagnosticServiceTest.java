package com.nexloko.lkl.module.hotel.service.writecard;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.security.core.LoginUser;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.CardClientDiagnosticReqVO;
import com.nexloko.lkl.module.hotel.service.sectorpassword.CardSectorPasswordService;
import org.junit.jupiter.api.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CardClientDiagnosticServiceTest {
    private final CardClientDiagnosticService service = new CardClientDiagnosticService();
    private final CardSectorPasswordService access = mock(CardSectorPasswordService.class);

    @BeforeEach void login() {
        ReflectionTestUtils.setField(service, "passwords", access);
        LoginUser user = new LoginUser(); user.setId(7L);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, null));
    }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }

    @Test void acceptsOnlyAllowlistedReasonsWithBoundedSectorAndAuthorizedStore() {
        CardClientDiagnosticReqVO request = new CardClientDiagnosticReqVO();
        request.setStoreId(1L); request.setReason("CARD_KEY_033"); request.setSector(6);
        assertTrue(service.resolve(request).getMessage().contains("第 6 扇区"));
        verify(access).requireStoreAccess(1L);
        request.setSector(16);
        assertThrows(ServiceException.class, () -> service.resolve(request));
        request.setSector(6); request.setReason("任意客户端错误文案");
        assertThrows(ServiceException.class, () -> service.resolve(request));
    }

    @Test void loginRequiredButNoStoreNeededToExplainStoreSelection() {
        CardClientDiagnosticReqVO request = new CardClientDiagnosticReqVO();
        request.setStoreId(0L); request.setReason("CARD_KEY_002");
        assertTrue(service.resolve(request).getMessage().contains("选择门店"));
        verifyNoInteractions(access);
        SecurityContextHolder.clearContext();
        assertThrows(AccessDeniedException.class, () -> service.resolve(request));
    }
}
