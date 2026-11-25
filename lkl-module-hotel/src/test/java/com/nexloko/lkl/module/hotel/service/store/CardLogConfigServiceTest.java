package com.nexloko.lkl.module.hotel.service.store;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.controller.admin.store.vo.CardLogConfigRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.store.vo.CardLogConfigSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.store.CardLogConfigMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import org.junit.jupiter.api.Test;

import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.STORE_CARD_LOG_CONFIG_INCOMPLETE;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.STORE_CARD_LOG_CONFIG_STALE;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.STORE_CARD_LOG_SECTOR_CONFLICT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CardLogConfigServiceTest {

    private static final long STORE_ID = 47L;
    private static final String TEST_PASSWORD = "aB".repeat(6);

    private final StoreService storeService = mock(StoreService.class);
    private final StoreMapper storeMapper = mock(StoreMapper.class);
    private final CardLogConfigMapper mapper = mock(CardLogConfigMapper.class);
    private final CardLogConfigService service = new CardLogConfigService(storeService, storeMapper, mapper);

    @Test
    void unconfiguredStoresReturnExplicitNulls() throws Exception {
        CardLogConfigRespVO snapshot = new CardLogConfigRespVO();
        snapshot.setStoreId(STORE_ID);
        snapshot.setVersion(0);
        when(mapper.selectConfig(STORE_ID)).thenReturn(snapshot);

        ObjectMapper json = new ObjectMapper().setSerializationInclusion(JsonInclude.Include.NON_NULL);
        assertEquals(json.readTree("{\"storeId\":47,\"cardSector\":null,\"cardSectorPwd\":null,\"version\":0}"),
                json.readTree(json.writeValueAsString(service.get(STORE_ID))));
        verify(storeService).validateCurrentUserCanAccessStore(STORE_ID);
    }

    @Test
    void resetRequiresBothFieldsToBeExplicitlyNull() throws Exception {
        ObjectMapper json = new ObjectMapper();
        assertThrows(JsonProcessingException.class, () -> json.readValue("{\"storeId\":47,\"version\":2}",
                CardLogConfigSaveReqVO.class));
        CardLogConfigSaveReqVO reset = json.readValue(
                "{\"storeId\":47,\"cardSector\":null,\"cardSectorPwd\":null,\"version\":2}",
                CardLogConfigSaveReqVO.class);
        assertNull(reset.getCardSector());
        assertNull(reset.getCardSectorPwd());
        when(storeMapper.selectCardConfigForUpdate(STORE_ID)).thenReturn(new StoreDO());
        when(mapper.updateIfCurrent(STORE_ID, null, null, 2)).thenReturn(1);
        service.update(reset);
        verify(mapper).updateIfCurrent(STORE_ID, null, null, 2);
    }

    @Test
    void partialConfigurationFailsBeforePersistence() {
        ServiceException error = assertThrows(ServiceException.class,
                () -> service.update(new CardLogConfigSaveReqVO(STORE_ID, 6, null, 0)));
        assertEquals(STORE_CARD_LOG_CONFIG_INCOMPLETE.getCode(), error.getCode());
        verifyNoInteractions(storeMapper, mapper);
    }

    @Test
    void configuredLogSectorCannotOverlapImplicitWriteSector() {
        when(storeMapper.selectCardConfigForUpdate(STORE_ID)).thenReturn(new StoreDO());
        ServiceException error = assertThrows(ServiceException.class,
                () -> service.update(new CardLogConfigSaveReqVO(STORE_ID, 5, TEST_PASSWORD, 0)));
        assertEquals(STORE_CARD_LOG_SECTOR_CONFLICT.getCode(), error.getCode());
        verifyNoInteractions(mapper);
    }

    @Test
    void resetCannotOverlapTheLegacyLogSector() {
        StoreDO store = new StoreDO();
        store.setCardSector(6);
        when(storeMapper.selectCardConfigForUpdate(STORE_ID)).thenReturn(store);
        ServiceException error = assertThrows(ServiceException.class,
                () -> service.update(new CardLogConfigSaveReqVO(STORE_ID, null, null, 0)));
        assertEquals(STORE_CARD_LOG_SECTOR_CONFLICT.getCode(), error.getCode());
        verifyNoInteractions(mapper);
    }

    @Test
    void staleVersionCannotOverwriteConfiguration() {
        when(storeMapper.selectCardConfigForUpdate(STORE_ID)).thenReturn(new StoreDO());
        ServiceException error = assertThrows(ServiceException.class,
                () -> service.update(new CardLogConfigSaveReqVO(STORE_ID, 6, TEST_PASSWORD, 3)));
        assertEquals(STORE_CARD_LOG_CONFIG_STALE.getCode(), error.getCode());
        verify(mapper).updateIfCurrent(STORE_ID, 6, "AB".repeat(6), 3);
    }
}
