package com.nexloko.lkl.module.hotel.service.userstore;

import com.nexloko.lkl.module.hotel.controller.admin.userstore.UserStoreAssignReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.userstore.UserStoreSimpleRespVO;

import java.util.List;

/**
 * 用户门店授权 Service
 *
 * 关闭多租户后：
 * 1. 不再根据 tenantId 查询门店；
 * 2. 用户授权关系直接按 userId + storeId 维护；
 * 3. 顶部门店下拉框根据当前登录用户查询授权门店；
 * 4. 超级管理员默认拥有全部门店权限；
 * 5. 普通用户只拥有 system_user_store 表中授权的门店权限。
 */
public interface UserStoreService {

    /**
     * 查询系统内所有门店。
     *
     * 用于用户门店授权页面右侧 Transfer 的数据源。
     */
    List<UserStoreSimpleRespVO> getAllStoreSimpleList();

    /**
     * 查询指定用户已授权的门店 ID。
     */
    List<Long> getAuthorizedStoreIds(Long userId);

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
