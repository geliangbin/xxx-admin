package com.nexloko.lkl.module.hotel.service.userstore;

import com.nexloko.lkl.module.hotel.controller.admin.userstore.UserStoreAssignReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.userstore.UserStoreSimpleRespVO;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 用户门店授权 Service
 *
 * 关闭多租户后：
 * 1. 不再根据 tenantId 查询门店；
 * 2. 用户授权关系直接按 userId + storeId 维护；
 * 3. 顶部门店下拉框根据当前登录用户查询授权门店；
 * 4. 只有超级管理员默认拥有全部门店权限；
 * 5. 平台管理员、平台员工、门店管理员和门店员工均按 system_user_store 显式授权范围访问门店。
 */
public interface UserStoreService {

    /**
     * 门店创建事务内部授予创建者新门店权限：仅启用的平台管理员需要落 system_user_store。
     * 超级管理员保留隐式全店权限，其他角色不因此获得越权授权。
     * 严禁用于普通用户授权接口。
     */
    void grantCreatedStoreToCreator(Long storeId);

    /** Global inventory and store access is never inferred from platform-layer identity. */
    default boolean hasGlobalStoreAccess() { return false; }

    /**
     * 查询当前操作人可授权的门店。
     * 超级管理员返回全部有效门店；其他角色只返回 system_user_store 中明确授权给本人的门店。
     *
     * 用于用户创建/编辑页面的门店候选项及用户门店授权页面数据源。
     */
    List<UserStoreSimpleRespVO> getAllStoreSimpleList();

    /**
     * 查询指定用户已授权的门店 ID。
     */
    List<Long> getAuthorizedStoreIds(Long userId);

    /**
     * 批量查询用户显式分配的有效门店，用于用户列表悬停展示。
     * 不在此接口展开超级管理员隐式拥有的全部门店；其他平台/门店角色均按显式授权记录展示。
     * 查询走批量 SQL，避免页面每行分别调用 authorized-store-ids。
     */
    Map<Long, List<UserStoreSimpleRespVO>> getAssignedStoreMap(Collection<Long> userIds);

    /**
     * 保存用户门店授权。
     */
    void assignUserStores(UserStoreAssignReqVO reqVO);

    /**
     * 查询当前登录用户已授权的门店。
     *
     * 顶部 StoreVisit 下拉框调用这个接口。
     */
    List<UserStoreSimpleRespVO> getLoginAuthorizedStoreList();

    /**
     * 判断当前登录用户是否有某个门店权限。
     */
    boolean hasStorePermission(Long storeId);

    /**
     * 查询当前登录用户有权限的门店 ID。
     */
    List<Long> getLoginAuthorizedStoreIds();

    /**
     * 判断指定用户是否属于平台层角色。
     *
     * <p>平台层角色的统一定义以 {@code RoleCodeEnum} 为准，包含：</p>
     * <ul>
     *     <li>super_admin</li>
     *     <li>tenant_admin</li>
     *     <li>crm_admin</li>
     *     <li>platform_admin</li>
     *     <li>platform_staff</li>
     * </ul>
     *
     * <p>平台层用户默认拥有全部有效门店权限，不依赖
     * {@code system_user_store} 中的逐店授权记录。</p>
     *
     * @param userId 用户 ID
     * @return 是否平台层用户
     */
    boolean isPlatformRoleUser(Long userId);

}
