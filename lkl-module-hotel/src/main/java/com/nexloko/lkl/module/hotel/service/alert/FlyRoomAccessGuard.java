package com.nexloko.lkl.module.hotel.service.alert;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.enums.CommonStatusEnum;
import com.nexloko.lkl.framework.datapermission.core.annotation.DataPermission;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.userstore.UserStoreMapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import com.nexloko.lkl.module.system.dal.dataobject.permission.RoleDO;
import com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO;
import com.nexloko.lkl.module.system.dal.mysql.user.AdminUserMapper;
import com.nexloko.lkl.module.system.enums.permission.RoleCodeEnum;
import com.nexloko.lkl.module.system.service.permission.PermissionService;
import com.nexloko.lkl.module.system.service.permission.RoleService;
import com.nexloko.lkl.module.system.service.user.UserAdministrationScope;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Flight-room authorization boundary. Functional RBAC remains in @PreAuthorize.
 * Store access and object ownership are checked independently, at service layer.
 * No platform role except the sole enabled super_admin implies access to all stores.
 */
@Component
@DataPermission(enable = false)
public class FlyRoomAccessGuard {
    @Resource private UserStoreService userStoreService;
    @Resource private UserStoreMapper userStoreMapper;
    @Resource private StoreMapper storeMapper;
    @Resource private AdminUserMapper adminUserMapper;
    @Resource private RoleService roleService;
    @Resource private PermissionService permissionService;
    @Resource private UserAdministrationScope userAdministrationScope;

    public Long requireActor() {
        Long actor = SecurityFrameworkUtils.getLoginUserId();
        if (actor == null || getSingleEnabledRoleCode(actor) == null) throw forbidden();
        return actor;
    }

    public List<Long> scopedStoreIds(Long requestedStoreId) {
        requireActor();
        List<Long> granted = userStoreService.getLoginAuthorizedStoreIds();
        if (granted == null || granted.isEmpty()) {
            if (requestedStoreId != null) throw forbidden();
            return Collections.emptyList();
        }
        if (requestedStoreId != null) {
            if (!granted.contains(requestedStoreId)) throw forbidden();
            return Collections.singletonList(requestedStoreId);
        }
        return granted.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
    }

    public void assertStore(Long storeId) {
        if (storeId == null || !scopedStoreIds(storeId).contains(storeId)) throw forbidden();
    }

    public void assertBindableUser(Long userId, Long storeId) {
        if (!isUserCurrentlyInStore(userId, storeId)) throw forbidden();
    }

    public boolean isUserCurrentlyInStore(Long userId, Long storeId) {
        if (userId == null || storeId == null) return false;
        AdminUserDO user = adminUserMapper.selectById(userId);
        if (user == null || Boolean.TRUE.equals(user.getDeleted())
                || (user.getStatus() != null && !Objects.equals(CommonStatusEnum.ENABLE.getStatus(), user.getStatus()))) {
            return false;
        }
        StoreDO store = storeMapper.selectByIdAndDeletedFalse(storeId);
        if (store == null || getSingleEnabledRoleCode(userId) == null) return false;
        return RoleCodeEnum.SUPER_ADMIN.getCode().equals(getSingleEnabledRoleCode(userId))
                || userStoreMapper.existsByUserIdAndStoreId(userId, storeId);
    }

    /**
     * 只有超级管理员可以直接维护影响所有酒店的全局预警模板。
     * 其它角色即使有当前酒店的规则修改权限，也只能生成/修改当前酒店覆盖规则。
     */
    public boolean isSuperAdministrator() {
        return RoleCodeEnum.SUPER_ADMIN.getCode().equals(getSingleEnabledRoleCode(requireActor()));
    }

    private String getSingleEnabledRoleCode(Long userId) {
        if (userId == null) return null;
        Set<Long> roleIds = permissionService.getUserRoleIdListByUserId(userId);
        if (roleIds == null || roleIds.isEmpty()) return null;
        List<RoleDO> roles = roleService.getRoleList(roleIds);
        if (roles == null) return null;
        List<RoleDO> enabled = roles.stream().filter(Objects::nonNull)
                .filter(role -> Objects.equals(CommonStatusEnum.ENABLE.getStatus(), role.getStatus()))
                .collect(Collectors.toList());
        return enabled.size() == 1 ? StrUtil.trim(enabled.get(0).getCode()) : null;
    }

    /** Only super/platform/store administrator may manage binding invitations. */
    public void assertBindingAdministrator() {
        String role = getSingleEnabledRoleCode(requireActor());
        if (!Objects.equals(role, RoleCodeEnum.SUPER_ADMIN.getCode())
                && !Objects.equals(role, RoleCodeEnum.PLATFORM_ADMIN.getCode())
                && !Objects.equals(role, RoleCodeEnum.STORE_ADMIN.getCode())) throw forbidden();
    }

    /** Only super/platform/store administrator may issue a QR, even for themselves. */
    public void assertQrIssuer(Long storeId, Long targetUserId) {
        Long actor = requireActor();
        assertBindingAdministrator();
        assertStore(storeId);
        assertBindableUser(targetUserId, storeId);
        if (Objects.equals(actor, targetUserId)) {
            userAdministrationScope.assertReadable(targetUserId);
        } else {
            userAdministrationScope.assertManageable(targetUserId);
        }
    }

    public static AccessDeniedException forbidden() {
        return new AccessDeniedException("无权访问当前飞房门店或人员");
    }
}
