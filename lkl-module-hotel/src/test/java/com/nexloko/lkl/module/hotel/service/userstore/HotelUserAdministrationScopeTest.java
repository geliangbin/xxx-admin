package com.nexloko.lkl.module.hotel.service.userstore;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.security.core.LoginUser;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.userstore.UserStoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.userstore.UserStoreMapper;
import com.nexloko.lkl.module.system.controller.admin.user.vo.user.UserSaveReqVO;
import com.nexloko.lkl.module.system.dal.dataobject.permission.RoleDO;
import com.nexloko.lkl.module.system.dal.dataobject.permission.UserRoleDO;
import com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO;
import com.nexloko.lkl.module.system.dal.mysql.permission.RoleMapper;
import com.nexloko.lkl.module.system.dal.mysql.permission.UserRoleMapper;
import com.nexloko.lkl.module.system.dal.mysql.user.AdminUserMapper;
import com.nexloko.lkl.module.system.service.permission.PermissionService;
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
class HotelUserAdministrationScopeTest {
    @Mock private AdminUserMapper adminUserMapper;
    @Mock private RoleMapper roleMapper;
    @Mock private UserRoleMapper userRoleMapper;
    @Mock private StoreMapper storeMapper;
    @Mock private UserStoreMapper userStoreMapper;
    @Mock private UserStoreService userStoreService;
    @Mock private PermissionService permissionService;
    @InjectMocks private HotelUserAdministrationScope scope;

    private final Map<Long, RoleDO> roles = new HashMap<>();
    private final Map<Long, List<Long>> userRoles = new HashMap<>();
    private final Map<Long, List<Long>> userStores = new HashMap<>();
    private final Map<Long, AdminUserDO> users = new HashMap<>();
    private final Map<Long, StoreDO> stores = new HashMap<>();
    private final List<String> assignmentOrder = new ArrayList<>();

    @BeforeEach
    void setUp() {
        LoginUser actor = new LoginUser();
        actor.setId(100L);
        actor.setUsername("store-admin-login");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(actor, null, Collections.emptyList()));
        role(1L, "store_admin", 0);
        role(2L, "store_staff", 0);
        role(3L, "platform_admin", 0);
        role(4L, "store_manager", 0);
        role(5L, "store_admin", 1);
        role(6L, "super_admin", 0);
        role(7L, "platform_staff", 0);
        user(100L, "1", Arrays.asList(1L), Arrays.asList(47L, 51L));
        user(200L, "1", Arrays.asList(2L), Arrays.asList(47L));
        store(47L, 470L);
        store(51L, 510L);
        store(99L, 990L);
        // Database calls are mocked; account-boundary decisions remain real.
        lenient().when(roleMapper.selectByIds(anyCollection())).thenAnswer(invocation ->
                ((Collection<Long>) invocation.getArgument(0)).stream().map(roles::get)
                        .filter(Objects::nonNull).collect(Collectors.toList()));
        lenient().when(userRoleMapper.selectListByUserId(anyLong())).thenAnswer(invocation ->
                userRoles.getOrDefault(invocation.getArgument(0), Collections.emptyList()).stream().map(id -> {
                    UserRoleDO row = new UserRoleDO();
                    row.setRoleId(id);
                    row.setUserId(invocation.getArgument(0));
                    return row;
                }).collect(Collectors.toList()));
        lenient().when(userStoreMapper.selectStoreIdsByUserId(anyLong())).thenAnswer(invocation ->
                userStores.getOrDefault(invocation.getArgument(0), Collections.emptyList()));
        lenient().when(adminUserMapper.selectById(anyLong())).thenAnswer(invocation -> users.get(invocation.getArgument(0)));
        lenient().when(adminUserMapper.selectByIds(anyCollection())).thenAnswer(invocation ->
                ((Collection<Long>) invocation.getArgument(0)).stream().map(users::get)
                        .filter(Objects::nonNull).collect(Collectors.toList()));
        lenient().when(userStoreMapper.selectList(any(LambdaQueryWrapper.class))).thenAnswer(invocation -> {
            List<UserStoreDO> rows = new ArrayList<>();
            userStores.forEach((userId, ids) -> ids.forEach(id -> {
                UserStoreDO row = new UserStoreDO();
                row.setUserId(userId);
                row.setStoreId(id);
                rows.add(row);
            }));
            return rows;
        });
        lenient().when(userRoleMapper.selectList(any(LambdaQueryWrapper.class))).thenAnswer(invocation -> {
            List<UserRoleDO> rows = new ArrayList<>();
            userRoles.forEach((userId, ids) -> ids.forEach(id -> {
                UserRoleDO row = new UserRoleDO();
                row.setUserId(userId);
                row.setRoleId(id);
                rows.add(row);
            }));
            return rows;
        });
        lenient().when(storeMapper.selectListByIds(anyList())).thenAnswer(invocation ->
                ((List<Long>) invocation.getArgument(0)).stream().map(stores::get)
                        .filter(Objects::nonNull).collect(Collectors.toList()));
        lenient().when(storeMapper.selectById(anyLong())).thenAnswer(invocation -> stores.get(invocation.getArgument(0)));
        // Only persistence is doubled: callbacks run the actual role/store guards before applying state.
        lenient().doAnswer(invocation -> {
            Long id = invocation.getArgument(0);
            Set<Long> ids = invocation.getArgument(1);
            scope.assertRoleAssignment(id, ids);
            userRoles.put(id, new ArrayList<>(ids));
            assignmentOrder.add("roles:" + id);
            return null;
        }).when(permissionService).assignUserRole(anyLong(), anySet());
        lenient().doAnswer(invocation -> {
            com.nexloko.lkl.module.hotel.controller.admin.userstore.UserStoreAssignReqVO request = invocation.getArgument(0);
            scope.assertStoreAssignment(request.getUserId(), request.getStoreIds());
            userStores.put(request.getUserId(), new ArrayList<>(request.getStoreIds()));
            assignmentOrder.add("stores:" + request.getUserId());
            return null;
        }).when(userStoreService).assignUserStores(any());
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void visibleUsersRequireTheirEntireStoreScopeAndExcludePlatformAccounts() {
        user(201L, "1", Arrays.asList(2L), Arrays.asList(47L, 99L));
        user(202L, "1", Arrays.asList(3L), Arrays.asList(47L));
        user(203L, "1", Arrays.asList(2L), Collections.emptyList());
        when(userStoreMapper.selectUserIdsByStoreIds(anyCollection())).thenReturn(Arrays.asList(100L, 200L, 201L, 202L, 203L));
        assertEquals(Arrays.asList(100L, 200L), scope.getVisibleUserIds(null));
        verify(adminUserMapper, never()).selectById(anyLong());
        verify(adminUserMapper, times(1)).selectByIds(anyCollection());
        verify(userStoreMapper, times(1)).selectList(any(LambdaQueryWrapper.class));
        assertThrows(ServiceException.class, () -> scope.assertReadable(201L));
        assertThrows(ServiceException.class, () -> scope.assertReadable(202L));
    }

    @Test
    void foreignStoreFilterCannotExpandVisibility() {
        assertTrue(scope.getVisibleUserIds(99L).isEmpty());
        verify(userStoreMapper, never()).selectUserIdsByStoreIds(anyCollection());
    }

    @Test
    void departmentChoicesComeOnlyFromRealAssignedStores() {
        assertEquals(Arrays.asList(470L, 510L), scope.getVisibleDeptIds());
    }

    @Test
    void ownAccountReadableButCannotBeManaged() {
        assertDoesNotThrow(() -> scope.assertReadable(100L));
        assertThrows(ServiceException.class, () -> scope.assertManageable(100L));
    }

    @Test
    void guessedUserIdCannotBeReadOrAssigned() {
        assertThrows(ServiceException.class, () -> scope.assertReadable(999L));
        assertThrows(ServiceException.class, () -> scope.assertStoreAssignment(999L, Arrays.asList(47L)));
    }

    @Test
    void mixedStoreTargetCannotBeTakenOverByReplacingAllAssignments() {
        userStores.put(200L, Arrays.asList(47L, 99L));
        assertThrows(ServiceException.class, () -> scope.assertRoleAssignment(200L, set(1L)));
        assertThrows(ServiceException.class, () -> scope.assertStoreAssignment(200L, Arrays.asList(47L)));
    }

    @Test
    void historicalMixedRoleOperatorFailsClosedInsteadOfInheritingSuperAdminScope() {
        // 历史账号同时绑定门店管理员和超级管理员：不得因为任意命中 super_admin 而获得全店权限。
        userRoles.put(100L, Arrays.asList(1L, 6L));

        assertFalse(scope.isSuperAdministrator());
        assertFalse(scope.isPlatformOperator());
        assertFalse(scope.isStoreScopedPlatformOperator());
        assertFalse(scope.isStoreScopedPlatformAdministrator());
        assertFalse(scope.isStoreAdministrator());
        assertThrows(ServiceException.class, () -> scope.validateSave(saveRequest()));
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> scope.assertSuperAdministrator());
    }

    @Test
    void disabledAdministratorAndStaffCannotManageUsers() {
        userRoles.put(100L, Arrays.asList(5L));
        assertFalse(scope.isStoreAdministrator());
        assertThrows(ServiceException.class, () -> scope.assertManageable(200L));
        userRoles.put(100L, Arrays.asList(2L));
        assertThrows(ServiceException.class, () -> scope.validateSave(saveRequest()));
    }

    @Test
    void createDerivesDepartmentFromBelongStoreRatherThanSubmittedDepartment() {
        UserSaveReqVO req = saveRequest();
        req.setDeptId(990L);
        scope.validateSave(req);
        assertEquals(470L, req.getDeptId());
    }

    @Test
    void createRequiresAtomicNonemptyGrantsAndRealBelongStore() {
        UserSaveReqVO req = saveRequest();
        req.setRoleIds(Collections.emptySet());
        assertThrows(ServiceException.class, () -> scope.validateSave(req));
        req.setRoleIds(set(2L));
        req.setStoreIds(Collections.emptyList());
        req.setBelongStoreId(null);
        assertThrows(ServiceException.class, () -> scope.validateSave(req));
        req.setStoreIds(Arrays.asList(47L));
        req.setBelongStoreId(51L);
        assertDoesNotThrow(() -> scope.validateSave(req));
        assertEquals(Arrays.asList(47L, 51L), req.getStoreIds());
        assertEquals(510L, req.getDeptId());
        req.setBelongStoreId(99L);
        assertThrows(ServiceException.class, () -> scope.validateSave(req));
        req.setBelongStoreId(47L);
        req.setStoreIds(Arrays.asList(47L, 404L));
        assertThrows(ServiceException.class, () -> scope.validateSave(req));
    }

    @Test
    void storeAdministratorCreateAcceptsMultipleOwnedStoresButOnlyOneRole() {
        UserSaveReqVO req = saveRequest();
        assertDoesNotThrow(() -> scope.validateSave(req));
        req.setStoreIds(Arrays.asList(47L, 51L));
        assertDoesNotThrow(() -> scope.validateSave(req));
        req.setStoreIds(Arrays.asList(47L, 47L));
        assertDoesNotThrow(() -> scope.validateSave(req));
        req.setStoreIds(Arrays.asList(47L));
        req.setRoleIds(new HashSet<>(Arrays.asList(1L, 2L)));
        assertThrows(ServiceException.class, () -> scope.validateSave(req));
        assertThrows(ServiceException.class, () -> scope.assertRoleAssignment(200L, set(1L, 2L)));
        req.setRoleIds(set(1L));
        assertDoesNotThrow(() -> scope.validateSave(req));
        req.setStoreIds(Arrays.asList(99L));
        req.setBelongStoreId(99L);
        assertThrows(ServiceException.class, () -> scope.validateSave(req));
        req.setStoreIds(Arrays.asList(51L));
        req.setBelongStoreId(47L);
        assertDoesNotThrow(() -> scope.validateSave(req));
        assertEquals(Arrays.asList(51L, 47L), req.getStoreIds());
        assertEquals(470L, req.getDeptId());
    }

    @Test
    void storeAdministratorCannotAssignPlatformDeprecatedDisabledOrUnknownRoles() {
        for (long id : new long[] {3L, 4L, 5L, 404L}) {
            assertThrows(ServiceException.class, () -> scope.assertRoleAssignment(200L, set(id)));
        }
    }

    @Test
    void storeAdministratorCanOnlyAssignNonemptyOwnedStores() {
        assertDoesNotThrow(() -> scope.assertStoreAssignment(200L, Arrays.asList(47L, 51L)));
        assertThrows(ServiceException.class, () -> scope.assertStoreAssignment(200L, Arrays.asList(99L)));
        assertThrows(ServiceException.class, () -> scope.assertStoreAssignment(200L, Collections.emptyList()));
    }

    @Test
    void newlyCreatedOwnAccountCanReceiveRolesThenStores() {
        UserSaveReqVO req = saveRequest();
        scope.validateSave(req);
        user(210L, "store-admin-login", Collections.emptyList(), Collections.emptyList());
        scope.saveAssignments(210L, req);
        assertEquals(Arrays.asList("roles:210", "stores:210"), assignmentOrder);
        assertEquals(Collections.singletonList(2L), userRoles.get(210L));
        assertEquals(Collections.singletonList(47L), userStores.get(210L));
        clearTargetGrants(210L);
        assertThrows(ServiceException.class, () -> scope.assertRoleAssignment(210L, set(2L)));
    }

    @Test
    void legacyNumericCreatorRemainsCompatibleDuringCreationAssignment() {
        user(211L, "100", Collections.emptyList(), Collections.emptyList());
        scope.saveAssignments(211L, saveRequest());
        assertEquals(Collections.singletonList(2L), userRoles.get(211L));
        assertEquals(Collections.singletonList(47L), userStores.get(211L));
    }

    @Test
    void oldOrphanWithMatchingCreatorCannotReceiveDirectRoleOrStoreAssignments() {
        for (String creator : Arrays.asList("store-admin-login", "100")) {
            user(212L, creator, Collections.emptyList(), Collections.emptyList());
            assertThrows(ServiceException.class, () -> scope.assertManageable(212L));
            assertThrows(ServiceException.class, () -> scope.assertRoleAssignment(212L, set(2L)));
            assertThrows(ServiceException.class, () -> scope.assertStoreAssignment(212L, Arrays.asList(47L)));
        }
    }

    @Test
    void scopedPlatformCannotAdoptOldOrphanWithMatchingCreator() {
        userRoles.put(100L, Arrays.asList(3L));
        user(212L, "store-admin-login", Collections.emptyList(), Collections.emptyList());
        assertThrows(ServiceException.class, () -> scope.assertStoreAssignment(212L, Arrays.asList(47L)));
        assertThrows(ServiceException.class, () -> scope.assertRoleAssignment(212L, set(3L)));
    }

    @Test
    void updateRequestCannotOpenTheCreationAssignmentException() {
        user(210L, "store-admin-login", Collections.emptyList(), Collections.emptyList());
        UserSaveReqVO req = saveRequest();
        req.setId(210L);
        assertThrows(ServiceException.class, () -> scope.saveAssignments(210L, req));
        assertTrue(userRoles.get(210L).isEmpty());
        assertTrue(userStores.get(210L).isEmpty());
    }

    @Test
    void creationAssignmentStillRequiresTheMatchingCreator() {
        user(210L, "another-operator", Collections.emptyList(), Collections.emptyList());
        assertThrows(ServiceException.class, () -> scope.saveAssignments(210L, saveRequest()));
        assertTrue(userRoles.get(210L).isEmpty());
        assertTrue(userStores.get(210L).isEmpty());
    }

    @Test
    void creationAssignmentContextIsClearedWhenPersistenceFails() {
        user(210L, "store-admin-login", Collections.emptyList(), Collections.emptyList());
        doAnswer(invocation -> {
            scope.assertRoleAssignment(invocation.getArgument(0), invocation.getArgument(1));
            throw new IllegalStateException("role storage failed");
        }).when(permissionService).assignUserRole(eq(210L), anySet());
        assertThrows(IllegalStateException.class, () -> scope.saveAssignments(210L, saveRequest()));
        assertThrows(ServiceException.class, () -> scope.assertRoleAssignment(210L, set(2L)));
        assertThrows(ServiceException.class, () -> scope.assertStoreAssignment(210L, Arrays.asList(47L)));
    }

    @Test
    void nestedCreationRestoresOuterTargetAndClearsInnerAndOuterOnExit() {
        user(210L, "store-admin-login", Collections.emptyList(), Collections.emptyList());
        user(211L, "store-admin-login", Collections.emptyList(), Collections.emptyList());
        doAnswer(invocation -> {
            scope.assertRoleAssignment(invocation.getArgument(0), invocation.getArgument(1));
            throw new IllegalStateException("nested role storage failed");
        }).when(permissionService).assignUserRole(eq(211L), anySet());
        doAnswer(invocation -> {
            Long target = invocation.getArgument(0);
            Set<Long> ids = invocation.getArgument(1);
            scope.assertRoleAssignment(target, ids);
            assertThrows(ServiceException.class, () -> scope.assertRoleAssignment(211L, set(2L)));
            assertThrows(IllegalStateException.class, () -> scope.saveAssignments(211L, saveRequest()));
            assertDoesNotThrow(() -> scope.assertRoleAssignment(210L, set(2L)));
            assertThrows(ServiceException.class, () -> scope.assertRoleAssignment(211L, set(2L)));
            userRoles.put(target, new ArrayList<>(ids));
            return null;
        }).when(permissionService).assignUserRole(eq(210L), anySet());
        scope.saveAssignments(210L, saveRequest());
        assertEquals(Collections.singletonList(47L), userStores.get(210L));
        clearTargetGrants(210L);
        assertThrows(ServiceException.class, () -> scope.assertRoleAssignment(210L, set(2L)));
        assertThrows(ServiceException.class, () -> scope.assertRoleAssignment(211L, set(2L)));
    }

    @Test
    void platformAdministratorCanDelegateFourBusinessRolesOnlyWithinGrantedStores() {
        userRoles.put(100L, Arrays.asList(3L)); // platform_admin owns 47, 51
        assertTrue(scope.isStoreScopedPlatformAdministrator());
        assertEquals(Arrays.asList(470L, 510L), scope.getVisibleDeptIds());
        assertThrows(ServiceException.class, () -> scope.validateSave(new UserSaveReqVO()));
        assertThrows(ServiceException.class, () -> scope.assertRoleAssignment(200L, set(1L, 2L)));
        for (long assignable : new long[]{1L, 2L, 3L, 7L}) {
            UserSaveReqVO req = saveRequest();
            req.setRoleIds(set(assignable));
            assertDoesNotThrow(() -> scope.validateSave(req));
            assertEquals(470L, req.getDeptId());
            assertDoesNotThrow(() -> scope.assertRoleAssignment(200L, set(assignable)));
        }
        assertThrows(ServiceException.class, () -> scope.assertRoleAssignment(200L, set(6L)));
        assertThrows(ServiceException.class, () -> scope.assertStoreAssignment(200L, Arrays.asList(47L, 99L)));
        UserSaveReqVO foreign = saveRequest();
        foreign.setStoreIds(Arrays.asList(47L, 99L));
        assertThrows(ServiceException.class, () -> scope.validateSave(foreign));
    }

    @Test
    void platformAdministratorCannotReadOrManageSuperOrMixedStoreUsers() {
        userRoles.put(100L, Arrays.asList(3L));
        user(201L, "any", Arrays.asList(3L), Arrays.asList(47L));
        user(202L, "any", Arrays.asList(6L), Arrays.asList(47L));
        user(203L, "any", Arrays.asList(7L), Arrays.asList(47L, 99L));
        when(userStoreMapper.selectUserIdsByStoreIds(anyCollection()))
                .thenReturn(Arrays.asList(100L, 200L, 201L, 202L, 203L));
        assertEquals(Arrays.asList(100L, 200L, 201L), scope.getVisibleUserIds(null));
        assertDoesNotThrow(() -> scope.assertManageable(201L));
        assertThrows(ServiceException.class, () -> scope.assertManageable(100L));
        assertThrows(ServiceException.class, () -> scope.assertManageable(202L));
        assertThrows(ServiceException.class, () -> scope.assertReadable(202L));
        assertThrows(ServiceException.class, () -> scope.assertReadable(203L));
    }

    @Test
    void platformAdministratorCanAssignStoresThenRolesForFreshAccount() {
        userRoles.put(100L, Arrays.asList(3L));
        user(210L, "store-admin-login", Collections.emptyList(), Collections.emptyList());
        UserSaveReqVO req = saveRequest();
        req.setStoreIds(Arrays.asList(47L, 51L));
        req.setRoleIds(set(3L));
        scope.validateSave(req);
        scope.saveAssignments(210L, req);
        assertEquals(Arrays.asList("stores:210", "roles:210"), assignmentOrder);
        assertEquals(Arrays.asList(47L, 51L), userStores.get(210L));
        assertEquals(Collections.singletonList(3L), userRoles.get(210L));
    }

    @Test
    void superAdministratorRetainsLegacyUnrestrictedAccountManagement() {
        userRoles.put(100L, Arrays.asList(6L));
        assertNull(scope.getVisibleUserIds(null));
        assertNull(scope.getVisibleDeptIds());
        assertDoesNotThrow(() -> scope.validateSave(new UserSaveReqVO()));
        assertDoesNotThrow(() -> scope.assertRoleAssignment(200L, set(6L)));
    }

    @Test
    void lastGrantRevocationNeverMakesPlatformStaffGlobal() {
        userRoles.put(100L, Arrays.asList(7L));
        userStores.put(100L, Collections.emptyList());
        assertTrue(scope.isStoreScopedPlatformOperator());
        assertEquals(Collections.emptyList(), scope.getVisibleUserIds(null));
        assertEquals(Collections.emptyList(), scope.getVisibleDeptIds());
        assertThrows(ServiceException.class, () -> scope.assertManageable(200L));
        assertThrows(ServiceException.class, () -> scope.validateSave(new UserSaveReqVO()));
    }

    @Test
    void platformAdministratorCannotDelegateLegacyPlatformRoles() {
        userRoles.put(100L, Arrays.asList(3L));
        role(8L, "tenant_admin", 0);
        role(9L, "crm_admin", 0);
        role(10L, "custom_platform_role", 0);
        for (long forbidden : new long[]{8L, 9L, 10L}) {
            assertThrows(ServiceException.class, () -> scope.assertRoleAssignment(200L, set(forbidden)));
        }
    }

    @Test
    void legacyPlatformRolesWithoutStoresAreAlsoDenyByDefault() {
        for (String legacy : new String[]{"tenant_admin", "crm_admin"}) {
            role(8L, legacy, 0);
            userRoles.put(100L, Arrays.asList(8L));
            userStores.put(100L, Collections.emptyList());
            assertTrue(scope.isStoreScopedPlatformOperator());
            assertEquals(Collections.emptyList(), scope.getVisibleUserIds(null));
        }
    }

    @Test
    void onlyEnabledSuperAdministratorIsGlobalAuthority() {
        userRoles.put(100L, Arrays.asList(6L));
        assertTrue(scope.isSuperAdministrator());
        assertDoesNotThrow(() -> scope.assertSuperAdministrator());
        roles.get(6L).setStatus(1);
        assertFalse(scope.isSuperAdministrator());
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> scope.assertSuperAdministrator());
    }

    private void clearTargetGrants(Long userId) {
        userRoles.put(userId, Collections.emptyList());
        userStores.put(userId, Collections.emptyList());
    }

    @Test
    void superProvisioningStillRequiresExplicitGrantsForNonSuperPlatformTargets() {
        userRoles.put(100L, Arrays.asList(6L));
        UserSaveReqVO request = new UserSaveReqVO();
        request.setRoleIds(set(3L));
        assertThrows(ServiceException.class, () -> scope.validateSave(request));
        request.setStoreIds(Arrays.asList(47L));
        assertDoesNotThrow(() -> scope.validateSave(request));
        userRoles.put(200L, Arrays.asList(3L));
        assertThrows(ServiceException.class,
                () -> scope.assertStoreAssignment(200L, Arrays.asList((Long) null)));
        // Explicit revocation by super is allowed: zero grants stays zero access.
        assertDoesNotThrow(() -> scope.assertStoreAssignment(200L, Collections.emptyList()));
    }

    private UserSaveReqVO saveRequest() {
        UserSaveReqVO req = new UserSaveReqVO();
        req.setRoleIds(set(2L));
        req.setStoreIds(Arrays.asList(47L));
        req.setBelongStoreId(47L);
        return req;
    }

    private static Set<Long> set(Long id) {
        return Collections.singleton(id);
    }

    private static Set<Long> set(Long first, Long second) {
        return new HashSet<>(Arrays.asList(first, second));
    }

    private void role(Long id, String code, int status) {
        RoleDO row = new RoleDO();
        row.setId(id);
        row.setCode(code);
        row.setStatus(status);
        roles.put(id, row);
    }

    private void user(Long id, String creator, List<Long> roleIds, List<Long> storeIds) {
        AdminUserDO row = new AdminUserDO();
        row.setId(id);
        row.setCreator(creator);
        users.put(id, row);
        userRoles.put(id, roleIds);
        userStores.put(id, storeIds);
    }

    private void store(Long id, Long deptId) {
        StoreDO row = new StoreDO();
        row.setId(id);
        row.setDeptId(deptId);
        stores.put(id, row);
    }
}
