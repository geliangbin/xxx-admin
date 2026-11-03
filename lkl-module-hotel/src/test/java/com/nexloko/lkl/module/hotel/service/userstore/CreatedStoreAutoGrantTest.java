package com.nexloko.lkl.module.hotel.service.userstore;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.security.core.LoginUser;
import com.nexloko.lkl.module.hotel.dal.mysql.userstore.UserStoreMapper;
import com.nexloko.lkl.module.system.service.user.UserAdministrationScope;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

/** 新店授权仅针对创建者的角色，不依赖任何前端 storeIds。 */
@ExtendWith(MockitoExtension.class)
class CreatedStoreAutoGrantTest {
    @Mock private UserStoreMapper userStoreMapper;
    @Mock private UserAdministrationScope userAdministrationScope;
    @InjectMocks private UserStoreServiceImpl userStoreService;

    @BeforeEach
    void signIn() {
        LoginUser user = new LoginUser();
        user.setId(100L);
        user.setUsername("platform-admin-test");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, Collections.emptyList()));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void platformAdminGetsOnlyOwnNewStore() {
        when(userAdministrationScope.isStoreScopedPlatformAdministrator()).thenReturn(true);
        userStoreService.grantCreatedStoreToCreator(500L);
        verify(userStoreMapper).existsByUserIdAndStoreId(100L, 500L);
        verify(userStoreMapper).insertUserStore(100L, 500L, 1L);
        verifyNoMoreInteractions(userStoreMapper);
    }

    @Test
    void grantIsIdempotentWhenRelationAlreadyExists() {
        when(userAdministrationScope.isStoreScopedPlatformAdministrator()).thenReturn(true);
        when(userStoreMapper.existsByUserIdAndStoreId(100L, 500L)).thenReturn(true);
        userStoreService.grantCreatedStoreToCreator(500L);
        verify(userStoreMapper, never()).insertUserStore(anyLong(), anyLong(), anyLong());
    }

    @Test
    void superAdminKeepsImplicitAccessWithoutNewRelation() {
        when(userAdministrationScope.isSuperAdministrator()).thenReturn(true);
        userStoreService.grantCreatedStoreToCreator(500L);
        verifyNoInteractions(userStoreMapper);
    }

    @Test
    void platformStaffAndStoreAdminCannotAutoGrant() {
        userStoreService.grantCreatedStoreToCreator(500L);
        verifyNoInteractions(userStoreMapper);
    }

    @Test
    void invalidStoreIdIsRejected() {
        assertThrows(ServiceException.class, () -> userStoreService.grantCreatedStoreToCreator(null));
        assertThrows(ServiceException.class, () -> userStoreService.grantCreatedStoreToCreator(0L));
        verifyNoInteractions(userStoreMapper);
    }

    @Test
    void anonymousRequestCannotAutoGrant() {
        SecurityContextHolder.clearContext();
        assertThrows(ServiceException.class, () -> userStoreService.grantCreatedStoreToCreator(500L));
        verifyNoInteractions(userStoreMapper);
    }
}
