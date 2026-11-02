package com.nexloko.lkl.module.hotel.service.store;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.security.core.LoginUser;
import com.nexloko.lkl.module.hotel.controller.admin.store.vo.StoreSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;
import java.util.Collections;

import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.STORE_NOT_EXISTS;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StoreMutationAuthorizationTest {
    @Mock private StoreMapper storeMapper;
    @Mock private UserStoreService userStoreService;
    @InjectMocks private StoreServiceImpl service;

    @BeforeEach
    void login() {
        LoginUser actor = new LoginUser();
        actor.setId(100L);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(actor, null, Collections.emptyList()));
        StoreDO store = new StoreDO();
        store.setId(99L);
        when(storeMapper.selectByIdAndDeletedFalse(99L)).thenReturn(store);
    }

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void cannotUpdateAnUnassignedStore() {
        StoreSaveReqVO save = new StoreSaveReqVO();
        save.setId(99L);
        ServiceException error = assertThrows(ServiceException.class, () -> service.updateStore(save));
        assertEquals(STORE_NOT_EXISTS.getCode(), error.getCode());
        verify(storeMapper, never()).updateById(any(StoreDO.class));
    }

    @Test
    void cannotDeleteAnUnassignedStore() {
        ServiceException error = assertThrows(ServiceException.class, () -> service.deleteStore(99L));
        assertEquals(STORE_NOT_EXISTS.getCode(), error.getCode());
        verify(storeMapper, never()).deleteById(anyLong());
    }

    @Test
    void mixedBatchValidatesEveryStoreBeforeAnyDeletion() {
        StoreDO ownStore = new StoreDO();
        ownStore.setId(47L);
        when(storeMapper.selectByIdAndDeletedFalse(47L)).thenReturn(ownStore);
        when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        ServiceException error = assertThrows(ServiceException.class,
                () -> service.deleteStoreListByIds(Arrays.asList(47L, 99L)));
        assertEquals(STORE_NOT_EXISTS.getCode(), error.getCode());
        verify(userStoreService).hasStorePermission(47L);
        verify(userStoreService).hasStorePermission(99L);
        verify(storeMapper, never()).deleteByIds(anyCollection());
        verify(storeMapper, never()).deleteById(anyLong());
    }
}
