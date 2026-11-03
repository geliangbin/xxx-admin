package com.nexloko.lkl.module.system.service.user;

import com.nexloko.lkl.module.system.controller.admin.user.vo.user.UserSaveReqVO;
import java.util.List;
import java.util.Set;

/**
 * 员工管理的门店边界。由 hotel 模块实现，避免 system 反向依赖 hotel。
 * null 范围仅表示平台账号不附加门店限制；空集合必须返回空数据。
 */
public interface UserAdministrationScope {
    /** Only an enabled super administrator has global authorization authority. */
    default boolean isSuperAdministrator() { return false; }
    default void assertSuperAdministrator() {
        if (!isSuperAdministrator()) {
            throw new org.springframework.security.access.AccessDeniedException("仅超级管理员可以管理公共权限定义和全局会话");
        }
    }
    boolean isPlatformOperator();
    boolean isStoreAdministrator();
    /** Platform administrator with explicit store grants, excluding super administrators. */
    default boolean isStoreScopedPlatformAdministrator() { return false; }
    /** Explicit store grants must limit all non-super platform accounts that carry grants. */
    default boolean isStoreScopedPlatformOperator() { return isStoreScopedPlatformAdministrator(); }
    List<Long> getVisibleUserIds(Long requestStoreId);
    List<Long> getVisibleDeptIds();
    void assertReadable(Long userId);
    void assertManageable(Long userId);
    void validateSave(UserSaveReqVO reqVO);
    void saveAssignments(Long userId, UserSaveReqVO reqVO);
    void assertRoleAssignment(Long userId, Set<Long> roleIds);
    void assertStoreAssignment(Long userId, List<Long> storeIds);
    void assertPlatformOperation();
    void removeUserStores(Long userId);
}
