package com.nexloko.lkl.module.system.service.permission;

import com.nexloko.lkl.module.system.controller.admin.permission.vo.menu.MenuSaveVO;
import com.nexloko.lkl.module.system.controller.admin.permission.vo.role.RoleSaveReqVO;
import com.nexloko.lkl.module.system.dal.dataobject.permission.MenuDO;
import com.nexloko.lkl.module.system.dal.dataobject.permission.RoleDO;
import com.nexloko.lkl.module.system.dal.mysql.permission.MenuMapper;
import com.nexloko.lkl.module.system.dal.mysql.permission.RoleMapper;
import com.nexloko.lkl.module.system.dal.mysql.permission.RoleMenuMapper;
import com.nexloko.lkl.module.system.service.user.UserAdministrationScope;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Global role/menu definitions affect users in every store, even when the actor has menu permissions. */
class SharedAuthorizationDefinitionBoundaryTest {

    @TestFactory
    Stream<DynamicTest> nonSuperCannotMutateSharedDefinitions() {
        UserAdministrationScope scope = mock(UserAdministrationScope.class);
        doThrow(new AccessDeniedException("super administrator required")).when(scope).assertSuperAdministrator();
        RoleServiceImpl roles = new RoleServiceImpl();
        MenuServiceImpl menus = new MenuServiceImpl();
        PermissionServiceImpl permissions = new PermissionServiceImpl();
        setScope(roles, scope);
        setScope(menus, scope);
        ReflectionTestUtils.setField(permissions, "administrationScope", scope);
        RoleMapper roleMapper = mock(RoleMapper.class);
        MenuMapper menuMapper = mock(MenuMapper.class);
        RoleMenuMapper roleMenuMapper = mock(RoleMenuMapper.class);
        RoleService roleService = mock(RoleService.class);
        ReflectionTestUtils.setField(roles, "roleMapper", roleMapper);
        ReflectionTestUtils.setField(menus, "menuMapper", menuMapper);
        ReflectionTestUtils.setField(permissions, "roleMenuMapper", roleMenuMapper);
        ReflectionTestUtils.setField(permissions, "roleService", roleService);
        return Stream.of(
                deny("create role", () -> roles.createRole(roleRequest(), null), roleMapper),
                deny("update role", () -> roles.updateRole(roleRequest()), roleMapper),
                deny("delete role", () -> roles.deleteRole(71L), roleMapper),
                deny("batch delete role", () -> roles.deleteRoleList(Collections.singletonList(71L)), roleMapper),
                deny("role department data scope", () -> roles.updateRoleDataScope(71L, 1, Collections.emptySet()), roleMapper),
                deny("create menu", () -> menus.createMenu(menuRequest()), menuMapper),
                deny("update menu permission string", () -> menus.updateMenu(menuRequest()), menuMapper),
                deny("delete menu", () -> menus.deleteMenu(81L), menuMapper),
                deny("batch delete menu", () -> menus.deleteMenuList(Collections.singletonList(81L)), menuMapper),
                deny("assign shared role menus", () -> permissions.assignRoleMenu(71L, Collections.singleton(81L)), roleMenuMapper),
                deny("assign shared role data scope", () -> permissions.assignRoleDataScope(71L, 1, Collections.emptySet()), roleService)
        );
    }

    @Test
    void superAdministratorCanCreateCustomRole() {
        RoleServiceImpl roles = new RoleServiceImpl();
        RoleMapper mapper = mock(RoleMapper.class);
        setScope(roles, mock(UserAdministrationScope.class));
        ReflectionTestUtils.setField(roles, "roleMapper", mapper);
        doAnswer(call -> { ((RoleDO) call.getArgument(0)).setId(901L); return 1; }).when(mapper).insert(any(RoleDO.class));
        assertEquals(901L, roles.createRole(roleRequest(), null));
    }

    @Test
    void superAdministratorCanUpdateMenuDefinition() {
        MenuServiceImpl menus = new MenuServiceImpl();
        MenuMapper mapper = mock(MenuMapper.class);
        setScope(menus, mock(UserAdministrationScope.class));
        ReflectionTestUtils.setField(menus, "menuMapper", mapper);
        when(mapper.selectById(81L)).thenReturn(new MenuDO().setId(81L));
        menus.updateMenu(menuRequest());
        verify(mapper).updateById(org.mockito.ArgumentMatchers.<MenuDO>argThat(menu -> "hotel:room:query".equals(menu.getPermission())));
    }

    @Test
    void superAdministratorCanAssignRoleMenus() {
        PermissionServiceImpl permissions = new PermissionServiceImpl();
        RoleMenuMapper mapper = mock(RoleMenuMapper.class);
        ReflectionTestUtils.setField(permissions, "administrationScope", mock(UserAdministrationScope.class));
        ReflectionTestUtils.setField(permissions, "roleMenuMapper", mapper);
        when(mapper.selectListByRoleId(71L)).thenReturn(Collections.emptyList());
        permissions.assignRoleMenu(71L, Collections.singleton(81L));
        verify(mapper).insertBatch(argThat(rows -> rows.size() == 1
                && rows.iterator().next().getRoleId().equals(71L)
                && rows.iterator().next().getMenuId().equals(81L)));
    }

    private DynamicTest deny(String name, org.junit.jupiter.api.function.Executable action, Object dependency) {
        return DynamicTest.dynamicTest(name, () -> {
            assertThrows(AccessDeniedException.class, action);
            verifyNoInteractions(dependency);
        });
    }

    private RoleSaveReqVO roleRequest() {
        return new RoleSaveReqVO().setId(71L).setName("Custom role").setCode("custom_support").setSort(1).setStatus(0);
    }

    private MenuSaveVO menuRequest() {
        return new MenuSaveVO().setId(81L).setName("Rooms").setType(3).setParentId(0L)
                .setSort(1).setStatus(0).setPermission("hotel:room:query");
    }
    private void setScope(Object target, UserAdministrationScope scope) {
        ReflectionTestUtils.setField(target, "administrationScope", scope);
    }

}
