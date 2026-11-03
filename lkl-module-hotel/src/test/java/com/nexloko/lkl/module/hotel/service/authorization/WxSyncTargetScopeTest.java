package com.nexloko.lkl.module.hotel.service.authorization;

import com.nexloko.lkl.module.hotel.controller.admin.alert.WxOfficialAccountController;
import com.nexloko.lkl.module.hotel.service.alert.WxOfficialAccountService;
import com.nexloko.lkl.module.system.service.user.UserAdministrationScope;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WxSyncTargetScopeTest {
    @Mock WxOfficialAccountService service;
    @Mock UserAdministrationScope administrationScope;
    @InjectMocks WxOfficialAccountController controller;

    @Test void outsideTargetCannotTriggerAdminReconciliation() {
        lenient().doThrow(new AccessDeniedException("outside account scope")).when(administrationScope).assertReadable(99L);
        assertThrows(AccessDeniedException.class, () -> controller.syncUserStores(99L));
        verifyNoInteractions(service);
    }
    @Test void readableTargetRetainsTheAdminSyncResult() {
        when(service.syncUserStoreBindings(100L)).thenReturn(2);
        assertEquals(2, controller.syncUserStores(100L).getData());
    }
}
