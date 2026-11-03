package com.nexloko.lkl.module.hotel.service.userstore;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.enums.CommonStatusEnum;
import com.nexloko.lkl.framework.datapermission.core.annotation.DataPermission;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.userstore.UserStoreAssignReqVO;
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
import com.nexloko.lkl.module.system.enums.permission.RoleCodeEnum;
import com.nexloko.lkl.module.system.service.permission.PermissionService;
import com.nexloko.lkl.module.system.service.user.UserAdministrationScope;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;
import static com.nexloko.lkl.module.system.enums.ErrorCodeConstants.ROLE_IS_DISABLE;
import static com.nexloko.lkl.module.system.enums.ErrorCodeConstants.ROLE_NOT_EXISTS;
import static com.nexloko.lkl.module.system.enums.ErrorCodeConstants.USER_NOT_EXISTS;

/** Account visibility and delegation use explicit store grants, never department ancestry. */
@Service
@DataPermission(enable = false)
public class HotelUserAdministrationScope implements UserAdministrationScope {
    @Resource private AdminUserMapper adminUserMapper;
    @Resource private UserRoleMapper userRoleMapper;
    @Resource private RoleMapper roleMapper;
    @Resource private StoreMapper storeMapper;
    @Resource private UserStoreMapper userStoreMapper;
    @Resource @Lazy private UserStoreService userStoreService;
    @Resource @Lazy private PermissionService permissionService;

    // 仅在新用户保存授权的同步调用期间有效，不能凭历史 creator 字段接管无门店账号。
    private final ThreadLocal<Long> creationAssignmentUserId = new ThreadLocal<>();

    /**
     * 当前操作者必须且只能有一个启用角色，才可获得对应管理身份。
     *
     * 历史版本允许多角色绑定，若仍采用“任意角色命中即授予身份”，
     * 一个同时绑定 store_admin + super_admin 的门店管理员会被提升为全局管理员，
     * 进而看到全部门店。这里对历史多角色账号 fail-closed：不授予任何管理身份，
     * 由超级管理员在用户管理中清理为唯一角色后恢复操作。
     */
    private RoleDO singleEnabledOperatorRole() {
        List<RoleDO> enabledRoles = rolesFor(SecurityFrameworkUtils.getLoginUserId()).stream()
                .filter(HotelUserAdministrationScope::enabled)
                .collect(Collectors.toList());
        return enabledRoles.size() == 1 ? enabledRoles.get(0) : null;
    }

    @Override
    public boolean isSuperAdministrator() {
        RoleDO role = singleEnabledOperatorRole();
        return role != null && RoleCodeEnum.SUPER_ADMIN.getCode().equals(code(role));
    }

    @Override
    public boolean isPlatformOperator() {
        RoleDO role = singleEnabledOperatorRole();
        return role != null && RoleCodeEnum.isPlatformLayerRole(code(role));
    }

    @Override
    public boolean isStoreScopedPlatformAdministrator() {
        RoleDO role = singleEnabledOperatorRole();
        return role != null && RoleCodeEnum.PLATFORM_ADMIN.getCode().equals(code(role));
    }

    @Override
    public boolean isStoreScopedPlatformOperator() {
        RoleDO role = singleEnabledOperatorRole();
        // Revoking the last explicit grant must never create implicit global access.
        return role != null && RoleCodeEnum.isPlatformLayerRole(code(role))
                && !RoleCodeEnum.SUPER_ADMIN.getCode().equals(code(role));
    }

    @Override
    public boolean isStoreAdministrator() {
        RoleDO role = singleEnabledOperatorRole();
        return role != null && RoleCodeEnum.STORE_ADMIN.getCode().equals(code(role));
    }

    @Override
    public List<Long> getVisibleUserIds(Long requestStoreId) {
        if (isPlatformOperator() && !isStoreScopedPlatformOperator()) {
            return requestStoreId == null ? null : userStoreMapper.selectUserIdsByStoreId(requestStoreId);
        }
        Long actor = SecurityFrameworkUtils.getLoginUserId();
        List<Long> authorized = operatorStoreIds();
        if (authorized.isEmpty() || (requestStoreId != null && !authorized.contains(requestStoreId))) {
            return Collections.emptyList();
        }
        List<Long> candidates = userStoreMapper.selectUserIdsByStoreIds(requestStoreId == null
                ? authorized : Collections.singletonList(requestStoreId));
        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> ids = candidates.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (ids.isEmpty()) {
            return Collections.emptyList();
        }
        // Batch the complete target grants and roles: overlap alone must never expose a mixed-scope account.
        Set<Long> existingUsers = adminUserMapper.selectByIds(ids).stream().map(AdminUserDO::getId)
                .collect(Collectors.toSet());
        Map<Long, List<Long>> storesByUser = userStoreMapper.selectList(new LambdaQueryWrapper<UserStoreDO>()
                        .in(UserStoreDO::getUserId, ids).eq(UserStoreDO::getDeleted, false)).stream()
                .filter(row -> row.getUserId() != null && row.getStoreId() != null)
                .collect(Collectors.groupingBy(UserStoreDO::getUserId,
                        Collectors.mapping(UserStoreDO::getStoreId, Collectors.toList())));
        List<UserRoleDO> bindings = userRoleMapper.selectList(new LambdaQueryWrapper<UserRoleDO>()
                .in(UserRoleDO::getUserId, ids));
        Set<Long> roleIds = bindings.stream().map(UserRoleDO::getRoleId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Set<Long> platformRoleIds = roleIds.isEmpty() ? Collections.emptySet()
                : roleMapper.selectByIds(roleIds).stream()
                        .filter(role -> enabled(role) && RoleCodeEnum.isPlatformLayerRole(code(role)))
                        .map(RoleDO::getId).collect(Collectors.toSet());
        Set<Long> platformUsers = bindings.stream().filter(row -> platformRoleIds.contains(row.getRoleId()))
                .map(UserRoleDO::getUserId).collect(Collectors.toSet());
        boolean scopedPlatform = isStoreScopedPlatformOperator();
        Set<Long> superRoleIds = roleIds.isEmpty() ? Collections.emptySet()
                : roleMapper.selectByIds(roleIds).stream()
                        .filter(role -> role != null && RoleCodeEnum.SUPER_ADMIN.getCode().equals(code(role)))
                        .map(RoleDO::getId).collect(Collectors.toSet());
        Set<Long> superUsers = bindings.stream().filter(row -> superRoleIds.contains(row.getRoleId()))
                .map(UserRoleDO::getUserId).collect(Collectors.toSet());
        return ids.stream().filter(existingUsers::contains)
                .filter(id -> scopedPlatform
                        ? !superUsers.contains(id) && AuthorizationBoundaryPolicy.hasFullStoreScope(
                            storesByUser.getOrDefault(id, Collections.emptyList()), authorized)
                        : AuthorizationBoundaryPolicy.canReadUser(Objects.equals(actor, id),
                            platformUsers.contains(id), storesByUser.getOrDefault(id, Collections.emptyList()), authorized))
                .collect(Collectors.toList());
    }

    @Override
    public List<Long> getVisibleDeptIds() {
        if (isPlatformOperator() && !isStoreScopedPlatformOperator()) {
            return null;
        }
        return operatorStores().stream().map(StoreDO::getDeptId).filter(Objects::nonNull).distinct()
                .collect(Collectors.toList());
    }

    @Override
    public void assertReadable(Long userId) {
        requireUser(userId);
        if (isStoreScopedPlatformOperator()) {
            if (Objects.equals(SecurityFrameworkUtils.getLoginUserId(), userId)) return;
            if (hasSuperRole(rolesFor(userId))
                    || !AuthorizationBoundaryPolicy.hasFullStoreScope(explicitStoreIds(userId), operatorStoreIds())) {
                throw exception(USER_ADMINISTRATION_SCOPE_FORBIDDEN);
            }
            return;
        }
        if (isPlatformOperator()) {
            return;
        }
        if (!AuthorizationBoundaryPolicy.canReadUser(Objects.equals(SecurityFrameworkUtils.getLoginUserId(), userId),
                hasEnabledPlatformRole(rolesFor(userId)), explicitStoreIds(userId), operatorStoreIds())) {
            throw exception(USER_ADMINISTRATION_SCOPE_FORBIDDEN);
        }
    }

    @Override
    public void assertManageable(Long userId) {
        AdminUserDO target = requireUser(userId);
        if (isStoreScopedPlatformOperator()) {
            if (!isStoreScopedPlatformAdministrator()) {
                throw exception(USER_ADMINISTRATION_SCOPE_FORBIDDEN);
            }
            List<RoleDO> targetRoles = rolesFor(userId);
            if (Objects.equals(SecurityFrameworkUtils.getLoginUserId(), userId) || hasSuperRole(targetRoles)) {
                throw exception(USER_ADMINISTRATION_SCOPE_FORBIDDEN);
            }
            List<Long> targetStores = explicitStoreIds(userId);
            if (AuthorizationBoundaryPolicy.hasFullStoreScope(targetStores, operatorStoreIds())) return;
            if (targetStores.isEmpty() && targetRoles.isEmpty() && isCreationAssignment(target)) return;
            throw exception(USER_ADMINISTRATION_SCOPE_FORBIDDEN);
        }
        if (isPlatformOperator()) {
            return;
        }
        Long actor = SecurityFrameworkUtils.getLoginUserId();
        List<RoleDO> targetRoles = rolesFor(userId);
        if (!AuthorizationBoundaryPolicy.canManageUser(isStoreAdministrator(), Objects.equals(actor, userId),
                hasEnabledPlatformRole(targetRoles), targetRoles.stream().map(HotelUserAdministrationScope::code)
                        .collect(Collectors.toList()), explicitStoreIds(userId), operatorStoreIds(), isCreationAssignment(target))) {
            throw exception(USER_ADMINISTRATION_SCOPE_FORBIDDEN);
        }
    }

    @Override
    public void validateSave(UserSaveReqVO reqVO) {
        if (reqVO == null) {
            throw exception(USER_ADMINISTRATION_ASSIGNMENT_INVALID);
        }
        boolean platform = isPlatformOperator();
        if (platform && !isStoreScopedPlatformOperator() && legacySave(reqVO)) {
            return;
        }
        if (!isSuperAdministrator() && !isStoreScopedPlatformAdministrator()
                && (platform || !isStoreAdministrator())) {
            throw exception(USER_ADMINISTRATION_SCOPE_FORBIDDEN);
        }
        if (reqVO.getId() != null) {
            assertManageable(reqVO.getId());
        }
        if (reqVO.getRoleIds() == null || reqVO.getRoleIds().size() != 1) {
            throw exception(USER_ADMINISTRATION_ASSIGNMENT_INVALID);
        }
        List<RoleDO> assignedRoles = validateRoles(reqVO.getRoleIds(), !platform);
        // 门店管理员可以给新用户分配其管理范围内的多家门店。
        // 角色仍由 validateRoles(storeOnly=true) 限定为门店管理员/门店员工，
        // 门店集合必须非空且完全包含于操作者自己的授权范围；禁止前端绕过后越权授权。
        // Only a super-admin target keeps implicit global access. Other targets need explicit grants.
        if (isSuperAdministrator() && hasEnabledSuperRole(assignedRoles)) {
            return;
        }
        // 超管可以预先创建未接管任何门店的平台管理员/平台员工。
        // 角色必须全部属于平台侧、门店集合和主门店都为空；门店端角色仍强制授权门店。
        // 后续由平台管理员创建门店时，另由创建事务自动补写自身授权。
        if (isSuperAdministrator() && !assignedRoles.isEmpty()
                && assignedRoles.stream().allMatch(role ->
                    RoleCodeEnum.PLATFORM_ADMIN.getCode().equals(code(role))
                    || RoleCodeEnum.PLATFORM_STAFF.getCode().equals(code(role)))
                && (reqVO.getStoreIds() == null || reqVO.getStoreIds().isEmpty())
                && reqVO.getBelongStoreId() == null) {
            reqVO.setStoreIds(Collections.emptyList());
            reqVO.setDeptId(null);
            return;
        }
        // 归属门店是独立的主门店字段，但必须同时落入多门店授权集合。
        // 即使调用方遗漏 storeIds，也在服务端补入归属门店，避免前端绕过 UI 约束。
        List<Long> requestedStoreIds = reqVO.getStoreIds() == null
                ? new ArrayList<>() : new ArrayList<>(reqVO.getStoreIds());
        Long requestedBelongStoreId = reqVO.getBelongStoreId();
        if (requestedBelongStoreId != null && !requestedStoreIds.contains(requestedBelongStoreId)) {
            requestedStoreIds.add(requestedBelongStoreId);
        }
        List<Long> storeIds = validateStoreIds(requestedStoreIds, true);
        if ((!platform || isStoreScopedPlatformOperator())
                && !AuthorizationBoundaryPolicy.hasFullStoreScope(storeIds, operatorStoreIds())) {
            throw exception(USER_ADMINISTRATION_SCOPE_FORBIDDEN);
        }
        // dept_id 是旧用户模型的单部门兼容字段，不再承担门店授权职责。
        // 多门店用户以 system_user_store(user_id, store_id) 为唯一授权事实源；
        // dept_id 仅取有效授权门店中的主门店部门。
        Long primaryStoreId = requestedBelongStoreId;
        if (primaryStoreId == null) {
            primaryStoreId = storeIds.get(0);
            reqVO.setBelongStoreId(primaryStoreId);
        }
        if (!storeIds.contains(primaryStoreId)) {
            throw exception(USER_ADMINISTRATION_ASSIGNMENT_INVALID);
        }
        // 保存授权关系时使用服务端归一化后的集合，确保归属门店不会只写入 dept_id 而遗漏授权表。
        reqVO.setStoreIds(storeIds);
        StoreDO primaryStore = storeMapper.selectById(primaryStoreId);
        if (primaryStore == null || Boolean.TRUE.equals(primaryStore.getDeleted()) || primaryStore.getDeptId() == null) {
            throw exception(USER_ADMINISTRATION_ASSIGNMENT_INVALID);
        }
        reqVO.setDeptId(primaryStore.getDeptId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveAssignments(Long userId, UserSaveReqVO reqVO) {
        if (legacySave(reqVO) && !isStoreScopedPlatformOperator()) {
            return;
        }
        Long previousCreationUserId = creationAssignmentUserId.get();
        try {
            if (reqVO.getId() == null) {
                creationAssignmentUserId.set(userId);
            }
            UserStoreAssignReqVO stores = new UserStoreAssignReqVO();
            stores.setUserId(userId);
            stores.setStoreIds(reqVO.getStoreIds());
            if (isStoreScopedPlatformAdministrator()) {
                // During create, the new account has neither roles nor stores. Assign stores first,
                // then roles; each step is validated, and both run in the caller's transaction.
                userStoreService.assignUserStores(stores);
                permissionService.assignUserRole(userId, reqVO.getRoleIds());
            } else {
                permissionService.assignUserRole(userId, reqVO.getRoleIds());
                userStoreService.assignUserStores(stores);
            }
        } finally {
            if (previousCreationUserId == null) {
                creationAssignmentUserId.remove();
            } else {
                creationAssignmentUserId.set(previousCreationUserId);
            }
        }
    }

    @Override
    public void assertRoleAssignment(Long userId, Set<Long> roleIds) {
        requireUser(userId);
        boolean platform = isPlatformOperator();
        if (roleIds == null || roleIds.size() != 1) {
            throw exception(USER_ADMINISTRATION_ASSIGNMENT_INVALID);
        }
        if (!platform || isStoreScopedPlatformOperator()) {
            assertManageable(userId);
        }
        validateRoles(roleIds, !platform);
    }

    @Override
    public void assertStoreAssignment(Long userId, List<Long> storeIds) {
        requireUser(userId);
        if (isStoreScopedPlatformOperator()) {
            assertManageable(userId);
            List<Long> validated = validateStoreIds(storeIds, true);
            if (!AuthorizationBoundaryPolicy.hasFullStoreScope(validated, operatorStoreIds())) {
                throw exception(USER_ADMINISTRATION_SCOPE_FORBIDDEN);
            }
            return;
        }
        if (isPlatformOperator()) {
            if (!hasEnabledSuperRole(rolesFor(userId))) validateStoreIds(storeIds, false);
            return;
        }
        assertManageable(userId);
        List<Long> normalized = validateStoreIds(storeIds, true);
        if (!AuthorizationBoundaryPolicy.hasFullStoreScope(normalized, operatorStoreIds())) {
            throw exception(USER_ADMINISTRATION_SCOPE_FORBIDDEN);
        }
    }

    @Override
    public void assertPlatformOperation() {
        if (!isPlatformOperator()) {
            throw exception(USER_ADMINISTRATION_SCOPE_FORBIDDEN);
        }
    }

    @Override
    public void removeUserStores(Long userId) {
        userStoreMapper.deletePhysicalByUserId(userId);
    }

    private static boolean hasSuperRole(List<RoleDO> roles) {
        return roles.stream().anyMatch(role -> role != null
                && RoleCodeEnum.SUPER_ADMIN.getCode().equals(code(role)));
    }

    private static boolean hasEnabledSuperRole(List<RoleDO> roles) {
        return roles.stream().anyMatch(role -> enabled(role)
                && RoleCodeEnum.SUPER_ADMIN.getCode().equals(code(role)));
    }

    private boolean isCreationAssignment(AdminUserDO target) {
        return Objects.equals(creationAssignmentUserId.get(), target.getId()) && createdByCurrentOperator(target);
    }

    private static boolean createdByCurrentOperator(AdminUserDO target) {
        String creator = target.getCreator() == null ? "" : target.getCreator().trim();
        Long actor = SecurityFrameworkUtils.getLoginUserId();
        String username = SecurityFrameworkUtils.getLoginUsername();
        return actor != null && (creator.equals(String.valueOf(actor))
                || (username != null && creator.equals(username.trim())));
    }

    private AdminUserDO requireUser(Long userId) {
        AdminUserDO user = userId == null ? null : adminUserMapper.selectById(userId);
        if (user == null) {
            throw exception(USER_NOT_EXISTS);
        }
        return user;
    }

    private List<RoleDO> validateRoles(Set<Long> roleIds, boolean storeOnly) {
        if (roleIds == null || roleIds.isEmpty()) {
            return Collections.emptyList();
        }
        if (roleIds.contains(null)) {
            throw exception(ROLE_NOT_EXISTS);
        }
        List<RoleDO> roles = roleMapper.selectByIds(roleIds);
        if (roles == null || roles.size() != roleIds.size()) {
            throw exception(ROLE_NOT_EXISTS);
        }
        for (RoleDO role : roles) {
            if (!enabled(role)) {
                throw exception(ROLE_IS_DISABLE, role.getName());
            }
            if ((!storeOnly && !isSuperAdministrator()
                    && !Arrays.asList("platform_admin", "platform_staff", "store_admin", "store_staff")
                        .contains(code(role)))
                    || "store_manager".equals(code(role))
                    || (RoleCodeEnum.SUPER_ADMIN.getCode().equals(code(role))
                        && !hasEnabledSuperRole(rolesFor(SecurityFrameworkUtils.getLoginUserId())))
                    || (storeOnly && !AuthorizationBoundaryPolicy.isAssignableStoreRole(code(role)))) {
                throw exception(USER_ADMINISTRATION_SCOPE_FORBIDDEN);
            }
        }
        return roles;
    }

    private List<Long> validateStoreIds(List<Long> storeIds, boolean required) {
        if (storeIds == null || storeIds.isEmpty()) {
            if (required) {
                throw exception(USER_ADMINISTRATION_ASSIGNMENT_INVALID);
            }
            return Collections.emptyList();
        }
        if (storeIds.contains(null)) {
            throw exception(STORE_NOT_EXISTS);
        }
        List<Long> normalized = new ArrayList<>(new LinkedHashSet<>(storeIds));
        Set<Long> existing = storeMapper.selectListByIds(normalized).stream()
                .filter(store -> !Boolean.TRUE.equals(store.getDeleted()))
                .map(StoreDO::getId).collect(Collectors.toSet());
        if (!existing.containsAll(normalized)) {
            throw exception(STORE_NOT_EXISTS);
        }
        return normalized;
    }

    private List<StoreDO> operatorStores() {
        List<Long> ids = explicitStoreIds(SecurityFrameworkUtils.getLoginUserId());
        return ids.isEmpty() ? Collections.emptyList() : storeMapper.selectListByIds(ids).stream()
                .filter(store -> !Boolean.TRUE.equals(store.getDeleted())).collect(Collectors.toList());
    }

    private List<Long> operatorStoreIds() {
        return operatorStores().stream().map(StoreDO::getId).filter(Objects::nonNull).distinct()
                .collect(Collectors.toList());
    }

    private List<Long> explicitStoreIds(Long userId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        List<Long> ids = userStoreMapper.selectStoreIdsByUserId(userId);
        return ids == null ? Collections.emptyList() : ids;
    }

    private List<RoleDO> rolesFor(Long userId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        List<UserRoleDO> bindings = userRoleMapper.selectListByUserId(userId);
        if (bindings == null || bindings.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> ids = bindings.stream().map(UserRoleDO::getRoleId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return ids.isEmpty() ? Collections.emptyList() : roleMapper.selectByIds(ids);
    }

    private static boolean hasEnabledPlatformRole(List<RoleDO> roles) {
        return roles.stream().anyMatch(role -> enabled(role) && RoleCodeEnum.isPlatformLayerRole(code(role)));
    }

    private static boolean enabled(RoleDO role) {
        return role != null && Objects.equals(CommonStatusEnum.ENABLE.getStatus(), role.getStatus());
    }

    private static String code(RoleDO role) {
        return role == null || role.getCode() == null ? null : role.getCode().trim();
    }

    private static boolean legacySave(UserSaveReqVO reqVO) {
        return reqVO.getRoleIds() == null && reqVO.getStoreIds() == null && reqVO.getBelongStoreId() == null;
    }
}
