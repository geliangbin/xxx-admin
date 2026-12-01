package com.nexloko.lkl.module.hotel.service.store;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.security.core.LoginUser;
import com.nexloko.lkl.module.hotel.controller.admin.store.vo.StoreCardConfigRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.service.sectorpassword.CardSectorPasswordService;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import com.nexloko.lkl.module.hotel.util.CardWriteConfigUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StoreCardAnalysisConfigTest {

    private static final long STORE_ID = 11L;
    private static final String UID = "0000AABB1122";
    private final StoreDO store = new StoreDO();
    private final StoreMapper stores = mock(StoreMapper.class);
    private final UserStoreService access = mock(UserStoreService.class);
    private final CardSectorPasswordService cardKeys = mock(CardSectorPasswordService.class);
    private final StoreServiceImpl service = new StoreServiceImpl();

    @BeforeEach
    void setUp() {
        LoginUser operator = new LoginUser();
        operator.setId(7L);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(operator, null));
        store.setId(STORE_ID);
        store.setCardSector(5);
        store.setCardSectorPwd(" ab1100000001 ");
        when(stores.selectByIdAndDeletedFalse(STORE_ID)).thenReturn(store);
        when(access.hasStorePermission(STORE_ID)).thenReturn(true);
        ReflectionTestUtils.setField(service, "storeMapper", stores);
        ReflectionTestUtils.setField(service, "userStoreService", access);
        ReflectionTestUtils.setField(service, "cardSectorPasswordService", cardKeys);
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void returnsNormalizedStoreDefaultAlongsideCardSpecificKeys() {
        when(cardKeys.resolveAppliedPassword(store, UID, 5)).thenReturn("CD2200000002");
        when(cardKeys.resolveAppliedPassword(store, UID, 6)).thenReturn("EF3300000003");

        StoreCardConfigRespVO result = service.getStoreCardConfig(STORE_ID, UID);

        assertEquals("AB1100000001", result.getStoreSectorPwd());
        assertEquals("CD2200000002", result.getCardSectorPwd());
        assertEquals("EF3300000003", result.getLogSectorPwd());
        assertFalse(result.toString().contains(result.getStoreSectorPwd()));
        assertFalse(result.toString().contains(result.getCardSectorPwd()));
        assertFalse(result.toString().contains(result.getLogSectorPwd()));
    }

    @Test
    void blankStoreConfigurationUsesExistingDefaultAndLastSectorHasNoLogKey() {
        store.setCardSectorPwd(null);
        store.setCardSector(15);
        when(cardKeys.resolveAppliedPassword(store, UID, 15)).thenReturn(CardWriteConfigUtil.DEFAULT_CARD_SECTOR_PWD);

        StoreCardConfigRespVO result = service.getStoreCardConfig(STORE_ID, UID);

        assertEquals(CardWriteConfigUtil.DEFAULT_CARD_SECTOR_PWD, result.getStoreSectorPwd());
        assertEquals(result.getStoreSectorPwd(), result.getCardSectorPwd());
        assertNull(result.getLogSectorPwd());
        verify(cardKeys, never()).resolveAppliedPassword(store, UID, 16);
    }

    @Test
    void storeConfigWithoutCardKeepsExistingValue() {
        StoreCardConfigRespVO result = service.getStoreCardConfig(STORE_ID);
        assertEquals("AB1100000001", result.getCardSectorPwd());
        assertNull(result.getStoreSectorPwd());
        verifyNoInteractions(cardKeys);
    }

    @Test
    void deniedStoreAccessDoesNotResolveCardKeys() {
        when(access.hasStorePermission(STORE_ID)).thenReturn(false);

        assertThrows(ServiceException.class, () -> service.getStoreCardConfig(STORE_ID, UID));
        verifyNoInteractions(cardKeys);
    }
}
