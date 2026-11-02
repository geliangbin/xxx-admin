package com.nexloko.lkl.module.hotel.service.userstore;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.security.core.LoginUser;
import com.nexloko.lkl.module.hotel.controller.admin.userstore.UserStoreAssignReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.userstore.UserStoreSimpleRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.userstore.UserStoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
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

import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserStoreAuthorizationBoundaryTest {
    @Mock private UserStoreMapper userStoreMapper;
    @Mock private StoreMapper storeMapper;
    @Mock private UserAdministrationScope userAdministrationScope;
    @InjectMocks private UserStoreServiceImpl service;

    @BeforeEach
    void login() {
        LoginUser actor = new LoginUser();
        actor.setId(100L);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(actor, null, Collections.emptyList()));
    }

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void storeChoicesOnlyExposeAssignedStores() {
        when(userStoreMapper.selectStoreIdsByUserId(100L)).thenReturn(Arrays.asList(47L));
        when(storeMapper.selectListByIds(anyList())).thenReturn(new ArrayList<>(Arrays.asList(store(47L))));
        assertEquals(Arrays.asList(47L), service.getAllStoreSimpleList().stream()
                .map(UserStoreSimpleRespVO::getId).collect(Collectors.toList()));
        verify(storeMapper, never()).selectSimpleList();
    }

    @Test
    void deniedDirectTargetLookupDoesNotLoadItsAssignments() {
        doThrow(new ServiceException(403, "denied")).when(userAdministrationScope).assertReadable(200L);
        assertThrows(ServiceException.class, () -> service.getAuthorizedStoreIds(200L));
        verifyNoInteractions(userStoreMapper, storeMapper);
    }

    @Test
    void targetStoreIdsAreIntersectedWithOperatorsStoresAfterReadValidation() {
        when(userStoreMapper.selectStoreIdsByUserId(100L)).thenReturn(Arrays.asList(47L));
        when(userStoreMapper.selectStoreIdsByUserId(200L)).thenReturn(Arrays.asList(47L, 99L));
        when(storeMapper.selectListByIds(anyList())).thenAnswer(invocation ->
                ((List<Long>) invocation.getArgument(0)).stream().map(UserStoreAuthorizationBoundaryTest::store)
                        .collect(Collectors.toList()));
        assertEquals(Arrays.asList(47L), service.getAuthorizedStoreIds(200L));
    }

    @Test
    void deniedAssignmentNeverClearsExistingRowsEvenForPlatformTarget() {
        UserStoreAssignReqVO req = new UserStoreAssignReqVO();
        req.setUserId(200L);
        req.setStoreIds(Collections.emptyList());
        doThrow(new ServiceException(403, "denied")).when(userAdministrationScope)
                .assertStoreAssignment(200L, Collections.emptyList());
        assertThrows(ServiceException.class, () -> service.assignUserStores(req));
        verify(userStoreMapper, never()).deletePhysicalByUserId(anyLong());
        verify(userStoreMapper, never()).insert(any(UserStoreDO.class));
    }

    @Test
    void batchAssignedDetailsAreBoundedToOperatorsStores() {
        when(userAdministrationScope.getVisibleUserIds(null)).thenReturn(Arrays.asList(200L));
        when(userStoreMapper.selectStoreIdsByUserId(100L)).thenReturn(Arrays.asList(47L));
        when(storeMapper.selectListByIds(anyList())).thenReturn(Arrays.asList(store(47L)));
        when(userStoreMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Arrays.asList(relation(47L), relation(99L)));
        when(storeMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Arrays.asList(store(47L), store(99L)));
        Map<Long, List<UserStoreSimpleRespVO>> result = service.getAssignedStoreMap(Arrays.asList(200L));
        assertEquals(Arrays.asList(47L), result.get(200L).stream().map(UserStoreSimpleRespVO::getId)
                .collect(Collectors.toList()));
    }

    @Test
    void batchLookupRejectsGuessedTargetsBeforeLoadingAssignments() {
        when(userAdministrationScope.getVisibleUserIds(null)).thenReturn(Arrays.asList(200L));
        assertThrows(ServiceException.class, () -> service.getAssignedStoreMap(Arrays.asList(999L)));
        verifyNoInteractions(userStoreMapper, storeMapper);
    }

    private static StoreDO store(Long id) {
        StoreDO row = new StoreDO();
        row.setId(id);
        row.setName("Store " + id);
        return row;
    }

    private static UserStoreDO relation(Long storeId) {
        UserStoreDO row = new UserStoreDO();
        row.setUserId(200L);
        row.setStoreId(storeId);
        return row;
    }
}
