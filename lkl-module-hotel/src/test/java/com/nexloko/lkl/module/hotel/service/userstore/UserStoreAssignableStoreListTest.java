package com.nexloko.lkl.module.hotel.service.userstore;

import com.nexloko.lkl.framework.security.core.LoginUser;
import com.nexloko.lkl.module.hotel.controller.admin.userstore.UserStoreSimpleRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.userstore.UserStoreMapper;
import com.nexloko.lkl.module.hotel.service.alert.WxOfficialAccountService;
import com.nexloko.lkl.module.system.service.permission.PermissionService;
import com.nexloko.lkl.module.system.service.permission.RoleService;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/** 用户创建/编辑的门店候选列表只能来自当前操作人的显式授权。 */
@ExtendWith(MockitoExtension.class)
class UserStoreAssignableStoreListTest {

    @Mock private UserStoreMapper userStoreMapper;
    @Mock private StoreMapper storeMapper;
    @Mock private PermissionService permissionService;
    @Mock private UserAdministrationScope userAdministrationScope;
    @Mock private RoleService roleService;
    @Mock private WxOfficialAccountService wxOfficialAccountService;

    @InjectMocks private UserStoreServiceImpl userStoreService;

    private final Map<Long, StoreDO> stores = new LinkedHashMap<>();

    @BeforeEach
    void signIn() {
        LoginUser user = new LoginUser();
        user.setId(100L);
        user.setUsername("store-admin-test");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, Collections.emptyList()));

        stores.put(47L, store(47L, "平台测试"));
        stores.put(51L, store(51L, "系统权限全量测试"));

        lenient().when(storeMapper.selectListByIds(anyCollection())).thenAnswer(invocation ->
                ((Collection<Long>) invocation.getArgument(0)).stream()
                        .map(stores::get).filter(Objects::nonNull).collect(Collectors.toList()));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void storeAdministratorWithOneGrantSeesOnlyThatOneStore() {
        when(userAdministrationScope.isSuperAdministrator()).thenReturn(false);
        when(userStoreMapper.selectStoreIdsByUserId(100L)).thenReturn(Collections.singletonList(47L));

        List<UserStoreSimpleRespVO> result = userStoreService.getAllStoreSimpleList();

        assertEquals(1, result.size());
        assertEquals(47L, result.get(0).getId());
        assertEquals("平台测试", result.get(0).getName());
        verify(storeMapper, never()).selectSimpleList();
    }

    @Test
    void platformAdministratorWithOneExplicitGrantDoesNotReceiveGlobalStoreCatalog() {
        when(userAdministrationScope.isSuperAdministrator()).thenReturn(false);
        when(userStoreMapper.selectStoreIdsByUserId(100L)).thenReturn(Collections.singletonList(47L));

        List<UserStoreSimpleRespVO> result = userStoreService.getAllStoreSimpleList();

        assertEquals(Collections.singletonList(47L), result.stream()
                .map(UserStoreSimpleRespVO::getId)
                .collect(Collectors.toList()));
        verify(storeMapper, never()).selectSimpleList();
    }

    @Test
    void onlySuperAdministratorReceivesAllStores() {
        when(userAdministrationScope.isSuperAdministrator()).thenReturn(true);
        when(storeMapper.selectSimpleList()).thenReturn(new ArrayList<>(stores.values()));

        List<UserStoreSimpleRespVO> result = userStoreService.getAllStoreSimpleList();

        assertEquals(2, result.size());
        verify(userStoreMapper, never()).selectStoreIdsByUserId(anyLong());
    }

    private static StoreDO store(Long id, String name) {
        StoreDO store = new StoreDO();
        store.setId(id);
        store.setName(name);
        store.setDeleted(false);
        return store;
    }
}
