package com.nexloko.lkl.module.system.service.permission;

import com.nexloko.lkl.module.system.controller.admin.oauth2.OAuth2TokenController;
import com.nexloko.lkl.module.system.controller.admin.oauth2.vo.token.OAuth2AccessTokenPageReqVO;
import com.nexloko.lkl.module.system.controller.admin.permission.MenuController;
import com.nexloko.lkl.module.system.controller.admin.permission.PermissionController;
import com.nexloko.lkl.module.system.controller.admin.permission.RoleController;
import com.nexloko.lkl.module.system.controller.admin.permission.vo.menu.MenuSaveVO;
import com.nexloko.lkl.module.system.controller.admin.permission.vo.permission.PermissionAssignRoleDataScopeReqVO;
import com.nexloko.lkl.module.system.controller.admin.permission.vo.permission.PermissionAssignRoleMenuReqVO;
import com.nexloko.lkl.module.system.controller.admin.permission.vo.role.RoleSaveReqVO;
import com.nexloko.lkl.module.system.service.auth.AdminAuthService;
import com.nexloko.lkl.module.system.service.oauth2.OAuth2TokenService;
import com.nexloko.lkl.module.system.service.tenant.TenantService;
import com.nexloko.lkl.module.system.service.user.UserAdministrationScope;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

/** Exercise controller bodies directly: a granted button permission must not override the global boundary. */
class GlobalAuthorizationControllerBoundaryTest {
    @TestFactory
    Stream<DynamicTest> globalDefinitionAndTokenRoutesRejectNonSuperBeforeServices() {
        UserAdministrationScope scope = mock(UserAdministrationScope.class);
        doThrow(new AccessDeniedException("super administrator required")).when(scope).assertSuperAdministrator();
        RoleService roles = mock(RoleService.class);
        MenuService menus = mock(MenuService.class);
        PermissionService permissions = mock(PermissionService.class);
        OAuth2TokenService tokens = mock(OAuth2TokenService.class);
        AdminAuthService auth = mock(AdminAuthService.class);
        TenantService tenants = mock(TenantService.class);
        RoleController roleController = new RoleController();
        MenuController menuController = new MenuController();
        PermissionController permissionController = new PermissionController();
        OAuth2TokenController tokenController = new OAuth2TokenController();
        setScope(roleController, scope);
        ReflectionTestUtils.setField(roleController, "roleService", roles);
        setScope(menuController, scope);
        ReflectionTestUtils.setField(menuController, "menuService", menus);
        ReflectionTestUtils.setField(permissionController, "administrationScope", scope);
        ReflectionTestUtils.setField(permissionController, "permissionService", permissions);
        ReflectionTestUtils.setField(permissionController, "roleService", roles);
        ReflectionTestUtils.setField(permissionController, "tenantService", tenants);
        setScope(tokenController, scope);
        ReflectionTestUtils.setField(tokenController, "oauth2TokenService", tokens);
        ReflectionTestUtils.setField(tokenController, "authService", auth);
        return Stream.of(
                deny("POST role/create", () -> roleController.createRole(new RoleSaveReqVO()), roles),
                deny("PUT role/update", () -> roleController.updateRole(new RoleSaveReqVO()), roles),
                deny("DELETE role/delete", () -> roleController.deleteRole(71L), roles),
                deny("DELETE role/delete-list", () -> roleController.deleteRoleList(Collections.singletonList(71L)), roles),
                deny("POST menu/create", () -> menuController.createMenu(new MenuSaveVO()), menus),
                deny("PUT menu/update", () -> menuController.updateMenu(new MenuSaveVO()), menus),
                deny("DELETE menu/delete", () -> menuController.deleteMenu(81L), menus),
                deny("DELETE menu/delete-list", () -> menuController.deleteMenuList(Collections.singletonList(81L)), menus),
                deny("GET permission/list-role-menus", () -> permissionController.getRoleMenuList(71L), permissions),
                deny("POST permission/assign-role-menu", () -> permissionController.assignRoleMenu(new PermissionAssignRoleMenuReqVO()), permissions, tenants),
                deny("POST permission/assign-role-data-scope", () -> permissionController.assignRoleDataScope(new PermissionAssignRoleDataScopeReqVO()), permissions),
                deny("GET oauth2-token/page", () -> tokenController.getAccessTokenPage(new OAuth2AccessTokenPageReqVO()), tokens),
                deny("DELETE oauth2-token/delete", () -> tokenController.deleteAccessToken("super-access-token"), auth),
                deny("DELETE oauth2-token/delete-list", () -> tokenController.deleteAccessTokenList(Collections.singletonList("super-access-token")), auth)
        );
    }

    private DynamicTest deny(String route, org.junit.jupiter.api.function.Executable action, Object... dependencies) {
        return DynamicTest.dynamicTest(route, () -> {
            assertThrows(AccessDeniedException.class, action);
            verifyNoInteractions(dependencies);
        });
    }
    private void setScope(Object target, UserAdministrationScope scope) {
        ReflectionTestUtils.setField(target, "administrationScope", scope);
    }

}
