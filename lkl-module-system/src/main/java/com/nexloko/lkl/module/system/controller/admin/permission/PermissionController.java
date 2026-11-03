package com.nexloko.lkl.module.system.controller.admin.permission;

import cn.hutool.core.collection.CollUtil;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.system.controller.admin.permission.vo.permission.PermissionAssignRoleDataScopeReqVO;
import com.nexloko.lkl.module.system.controller.admin.permission.vo.permission.PermissionAssignRoleMenuReqVO;
import com.nexloko.lkl.module.system.controller.admin.permission.vo.permission.PermissionAssignUserRoleReqVO;
import com.nexloko.lkl.module.system.service.permission.PermissionService;
import com.nexloko.lkl.module.system.service.permission.RoleService;
import org.springframework.security.access.AccessDeniedException;
import java.util.Collections;
import com.nexloko.lkl.module.system.service.user.UserAdministrationScope;
import com.nexloko.lkl.module.system.service.tenant.TenantService;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.Set;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

/**
 * 权限 Controller，提供赋予用户、角色的权限的 API 接口
 *
 * @author jack
 */
@Tag(name = "管理后台 - 权限")
@RestController
@RequestMapping("/system/permission")
public class PermissionController {

    @Resource
    private PermissionService permissionService;
    @Resource
    private RoleService roleService;
    @Resource
    private UserAdministrationScope administrationScope;
    @Resource
    private TenantService tenantService;

    @Operation(summary = "获得角色拥有的菜单编号")
    @Parameter(name = "roleId", description = "角色编号", required = true)
    @GetMapping("/list-role-menus")
    @PreAuthorize("@ss.hasPermission('system:permission:assign-role-menu')")
    public CommonResult<Set<Long>> getRoleMenuList(Long roleId) {
        administrationScope.assertSuperAdministrator();
        assertNonSuperRoleTarget(roleId);
        return success(permissionService.getRoleMenuListByRoleId(roleId));
    }

    @PostMapping("/assign-role-menu")
    @Operation(summary = "赋予角色菜单")
    @PreAuthorize("@ss.hasPermission('system:permission:assign-role-menu')")
    public CommonResult<Boolean> assignRoleMenu(@Validated @RequestBody PermissionAssignRoleMenuReqVO reqVO) {
        administrationScope.assertSuperAdministrator();
        assertNonSuperRoleTarget(reqVO.getRoleId());
        // 开启多物业的情况下，需要过滤掉未开通的菜单
        tenantService.handleTenantMenu(menuIds -> reqVO.getMenuIds().removeIf(menuId -> !CollUtil.contains(menuIds, menuId)));

        // 执行菜单的分配
        permissionService.assignRoleMenu(reqVO.getRoleId(), reqVO.getMenuIds());
        return success(true);
    }

    @PostMapping("/assign-role-data-scope")
    @Operation(summary = "赋予角色数据权限")
    @PreAuthorize("@ss.hasPermission('system:permission:assign-role-data-scope')")
    public CommonResult<Boolean> assignRoleDataScope(@Valid @RequestBody PermissionAssignRoleDataScopeReqVO reqVO) {
        administrationScope.assertSuperAdministrator();
        assertNonSuperRoleTarget(reqVO.getRoleId());
        permissionService.assignRoleDataScope(reqVO.getRoleId(), reqVO.getDataScope(), reqVO.getDataScopeDeptIds());
        return success(true);
    }

    @Operation(summary = "获得管理员拥有的角色编号列表")
    @Parameter(name = "userId", description = "用户编号", required = true)
    @GetMapping("/list-user-roles")
    @PreAuthorize("@ss.hasPermission('system:permission:assign-user-role') || @hotelUserAdministrationScope.isStoreScopedPlatformAdministrator()")
    public CommonResult<Set<Long>> listAdminRoles(@RequestParam("userId") Long userId) {
        administrationScope.assertReadable(userId);
        return success(permissionService.getUserRoleIdListByUserId(userId));
    }

    @Operation(summary = "赋予用户角色")
    @PostMapping("/assign-user-role")
    @PreAuthorize("@ss.hasPermission('system:permission:assign-user-role') || @hotelUserAdministrationScope.isStoreScopedPlatformAdministrator()")
    public CommonResult<Boolean> assignUserRole(@Validated @RequestBody PermissionAssignUserRoleReqVO reqVO) {
        permissionService.assignUserRole(reqVO.getUserId(), reqVO.getRoleIds());
        return success(true);
    }

    private void assertNonSuperRoleTarget(Long roleId) {
        if (administrationScope.isStoreScopedPlatformOperator()
                && roleService.hasAnySuperAdmin(Collections.singleton(roleId))) {
            throw new AccessDeniedException("平台管理员不能操作超级管理员角色");
        }
    }
}
