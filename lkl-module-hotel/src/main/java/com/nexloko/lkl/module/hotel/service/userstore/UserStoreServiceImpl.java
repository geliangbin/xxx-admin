package com.nexloko.lkl.module.hotel.service.userstore;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.enums.CommonStatusEnum;
import com.nexloko.lkl.framework.common.biz.system.logger.OperateLogRequestContext;
import com.nexloko.lkl.framework.datapermission.core.annotation.DataPermission;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.userstore.UserStoreAssignReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.userstore.UserStoreSimpleRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.userstore.UserStoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.userstore.UserStoreMapper;
import com.nexloko.lkl.module.hotel.service.alert.WxOfficialAccountService;
import com.nexloko.lkl.module.system.dal.dataobject.permission.RoleDO;
import com.nexloko.lkl.module.system.enums.permission.RoleCodeEnum;
import com.nexloko.lkl.module.system.service.permission.PermissionService;
import com.nexloko.lkl.module.system.service.permission.RoleService;
import com.nexloko.lkl.module.system.service.user.UserAdministrationScope;
import org.springframework.context.annotation.Lazy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.STORE_NOT_EXISTS;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.USER_ADMINISTRATION_SCOPE_FORBIDDEN;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.USER_STORE_ASSIGN_TARGET_USER_ID_EMPTY;

/**
 * 用户门店授权 Service 实现
 *
 * 关闭多租户后的核心原则：
 *
 * 1. 不再使用 TenantContextHolder；
 * 2. 不再根据 tenantId 查询授权；
 * 3. 不再根据 tenantId 删除授权；
 * 4. 授权关系只按 userId + storeId 维护；
 * 5. 只有启用的超级管理员拥有全部门店权限；
 * 6. 门店端角色只能访问 system_user_store 表里授权的门店；
 * 7. tenantId 字段如果数据库还存在，只作为旧表结构兼容字段固定写入 DEFAULT_TENANT_ID。
 *
 * 平台端角色统一以 {@link RoleCodeEnum} 的平台层定义为准。
 *
 * 门锁 / 门店系统角色：
 * 1. store_admin
 * 2. store_staff
 */
@Slf4j
@Service
public class UserStoreServiceImpl implements UserStoreService {

    /**
     * 默认租户 ID
     *
     * 注意：
     * 这个不是继续使用多租户。
     *
     * 作用：
     * 1. 兼容旧表 system_user_store.tenant_id NOT NULL 的情况；
     * 2. 避免插入时出现 Field 'tenant_id' doesn't have a default value；
     * 3. 关闭多租户后，这个值固定即可。
     */
    private static final Long DEFAULT_TENANT_ID = 1L;

    @Resource
    private UserStoreMapper userStoreMapper;

    @Resource
    private StoreMapper storeMapper;

    @Resource
    @Lazy
    private PermissionService permissionService;

    @Resource
    @Lazy
    private UserAdministrationScope userAdministrationScope;

    @Resource
    private RoleService roleService;

    @Resource
    private WxOfficialAccountService wxOfficialAccountService;

    /**
     * 系统内建授权：只在 StoreServiceImpl.createStore 的同一事务中调用。
     *
     * 这里刻意不调用 assignUserStores：那是全量替换接口，可能清除已有门店关系，
     * 并且有禁止对自己授权的管理范围校验。新店自动授权属于服务端可信业务动作。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataPermission(enable = false)
    public void grantCreatedStoreToCreator(Long storeId) {
        Long creatorId = SecurityFrameworkUtils.getLoginUserId();
        if (creatorId == null || storeId == null || storeId <= 0) {
            throw exception(USER_ADMINISTRATION_SCOPE_FORBIDDEN);
        }
        // 超级管理员不用显式授权。只有启用的平台管理员才自动领取新建门店；
        // 平台员工和门店管理员不因这个内部方法而被赋予新的权限。
        if (userAdministrationScope.isSuperAdministrator()
                || !userAdministrationScope.isStoreScopedPlatformAdministrator()) {
            return;
        }
        if (userStoreMapper.existsByUserIdAndStoreId(creatorId, storeId)) {
            return;
        }
        userStoreMapper.insertUserStore(creatorId, storeId, DEFAULT_TENANT_ID);
        log.info("[grantCreatedStoreToCreator][平台管理员新建门店自动授权 userId={}, storeId={}]",
                creatorId, storeId);
    }

    /**
     * 查询所有门店简单列表
     *
     * 用于：
     * 1. 用户门店授权页面；
     * 2. Transfer 左侧门店列表；
     * 3. 平台端账号给门店端员工授权门店。
     *
     * 注意：
     * 这里关闭数据权限。
     *
     * 原因：
     * 平台端角色，例如 platform_admin、platform_staff，
     * 可能没有绑定具体门店，如果这里被 DataPermissionInterceptor 加上门店过滤，
     * 就可能查不到门店，导致前端授权时提示“门店不存在”。
     */
    @Override
    @DataPermission(enable = false)
    public List<UserStoreSimpleRespVO> getAllStoreSimpleList() {
        if (!userAdministrationScope.isPlatformOperator()
                || userAdministrationScope.isStoreScopedPlatformOperator()) {
            return getLoginAuthorizedStoreList();
        }
        List<StoreDO> storeList = storeMapper.selectSimpleList();
        return convertStoreList(storeList);
    }

    /**
     * 查询指定用户已授权的门店 ID。
     *
     * 规则：
     * 1. 如果目标用户是平台端角色，直接返回所有门店 ID；
     * 2. 如果目标用户是门店端角色，返回 system_user_store 表中有效的授权门店 ID；
     * 3. 如果授权表里存在历史脏数据，例如门店已删除，这里会自动过滤掉不存在的门店 ID。
     */
    @Override
    @DataPermission(enable = false)
    public List<Long> getAuthorizedStoreIds(Long userId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        userAdministrationScope.assertReadable(userId);

        /*
         * 只有超级管理员拥有全部门店权限。
         *
         * 注意：
         * 平台端角色不需要在 system_user_store 中保存所有门店授权关系，
         * 否则门店越多，授权表数据会越来越大。
         */
        boolean platform = userAdministrationScope.isPlatformOperator();
        // A scoped platform target carries explicit grants; never expand it to every store.
        if (platform && hasEnabledRole(userId, RoleCodeEnum.SUPER_ADMIN.getCode())) {
            return getAllExistingStoreIds();
        }

        List<Long> storeIds = userStoreMapper.selectStoreIdsByUserId(userId);

        if (CollUtil.isEmpty(storeIds)) {
            return Collections.emptyList();
        }

        /*
         * 过滤掉已经不存在、已删除、被清理的门店 ID。
         */
        List<Long> validStoreIds = filterExistingStoreIds(storeIds);
        if (platform) {
            return validStoreIds;
        }
        Set<Long> visibleStoreIds = new HashSet<>(getLoginAuthorizedStoreIds());
        return validStoreIds.stream().filter(visibleStoreIds::contains).collect(Collectors.toList());
    }

    /**
     * 批量读取显式门店授权，先检查可见用户范围，再批量查询关联及有效门店。
     * 与 {@link #getAuthorizedStoreIds(Long)} 的语义不同：平台角色的隐式全店权限
     * 不算分配记录，避免后台列表把全部门店误认为手动分配的门店。
     */
    @Override
    @DataPermission(enable = false)
    public Map<Long, List<UserStoreSimpleRespVO>> getAssignedStoreMap(Collection<Long> userIds) {
        if (CollUtil.isEmpty(userIds)) {
            return Collections.emptyMap();
        }

        List<Long> normalizedIds = userIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (normalizedIds.isEmpty()) {
            return Collections.emptyMap();
        }

        // Use the batch scope instead of re-querying each target's grants and roles.
        boolean platform = userAdministrationScope.isPlatformOperator();
        if (!platform || userAdministrationScope.isStoreScopedPlatformOperator()) {
            List<Long> allowedUsers = userAdministrationScope.getVisibleUserIds(null);
            Set<Long> visibleUserIds = allowedUsers == null ? Collections.emptySet() : new HashSet<>(allowedUsers);
            Long actor = SecurityFrameworkUtils.getLoginUserId();
            if (normalizedIds.stream().anyMatch(id -> !Objects.equals(actor, id) && !visibleUserIds.contains(id))) {
                throw exception(USER_ADMINISTRATION_SCOPE_FORBIDDEN);
            }
        }
        Set<Long> visibleStoreIds = platform && !userAdministrationScope.isStoreScopedPlatformOperator()
                ? null : new HashSet<>(getLoginAuthorizedStoreIds());

        Map<Long, List<UserStoreSimpleRespVO>> result = new LinkedHashMap<>();
        normalizedIds.forEach(userId -> result.put(userId, new ArrayList<>()));

        List<UserStoreDO> relations = userStoreMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<UserStoreDO>()
                        .in(UserStoreDO::getUserId, normalizedIds)
                        .eq(UserStoreDO::getDeleted, false)
                        .orderByAsc(UserStoreDO::getId));
        if (CollUtil.isEmpty(relations)) {
            return result;
        }

        List<Long> storeIds = relations.stream()
                .map(UserStoreDO::getStoreId)
                .filter(Objects::nonNull)
                .filter(id -> visibleStoreIds == null || visibleStoreIds.contains(id))
                .distinct()
                .collect(Collectors.toList());
        if (storeIds.isEmpty()) {
            return result;
        }

        List<StoreDO> stores = storeMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<StoreDO>()
                        .in(StoreDO::getId, storeIds)
                        .eq(StoreDO::getDeleted, false));
        Map<Long, UserStoreSimpleRespVO> storeMap = convertStoreList(stores).stream()
                .filter(store -> visibleStoreIds == null || visibleStoreIds.contains(store.getId()))
                .collect(Collectors.toMap(UserStoreSimpleRespVO::getId, store -> store, (first, ignored) -> first));

        // 去重且保持授权记录的顺序；没有授权或门店已删除的用户返回空数组。
        Map<Long, Set<Long>> seenStoreIds = new HashMap<>();
        for (UserStoreDO relation : relations) {
            List<UserStoreSimpleRespVO> assigned = result.get(relation.getUserId());
            UserStoreSimpleRespVO store = storeMap.get(relation.getStoreId());
            if (assigned == null || store == null) {
                continue;
            }
            if (seenStoreIds.computeIfAbsent(relation.getUserId(), key -> new HashSet<>())
                    .add(relation.getStoreId())) {
                assigned.add(store);
            }
        }
        return result;
    }

    /**
     * Replace explicit user-store assignments after checking the complete old and new scope.
     * Platform operators retain all-store access; store administrators can delegate only their stores.
     * Platform target accounts keep implicit access and have obsolete explicit bindings removed.
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataPermission(enable = false)
    public void assignUserStores(UserStoreAssignReqVO reqVO) {
        if (reqVO == null || reqVO.getUserId() == null) {
            throw exception(USER_STORE_ASSIGN_TARGET_USER_ID_EMPTY);
        }

        // Validate the operator, target, and requested stores before any cleanup or deletion.
        userAdministrationScope.assertStoreAssignment(reqVO.getUserId(), reqVO.getStoreIds());

        /*
         * 第二步：获取被授权的目标用户 ID。
         */
        Long targetUserId = reqVO.getUserId();

        Long loginUserId = SecurityFrameworkUtils.getLoginUserId();

        /*
         * 第三步：如果目标用户是平台端角色，不需要维护门店授权关系。
         *
         * 这些账号默认拥有所有门店权限。
         *
         * 所以这里直接清空 system_user_store 中的旧绑定即可。
         * 防止以后门店新增、删除时，授权表出现大量无意义历史数据。
         */
        if (hasEnabledRole(targetUserId, RoleCodeEnum.SUPER_ADMIN.getCode())) {
            List<Long> oldStoreIds = userStoreMapper.selectStoreIdsByUserId(targetUserId);
            userStoreMapper.deletePhysicalByUserId(targetUserId);
            OperateLogRequestContext.describe(oldStoreIds.isEmpty() ? "NO_CHANGE" : "SUCCESS",
                    oldStoreIds.isEmpty()
                            ? "保存用户门店授权：目标用户 " + targetUserId + " 为平台角色，无需分配门店，未发生数据变更"
                            : "保存用户门店授权：目标用户 " + targetUserId + " 为平台角色，已清理 " + oldStoreIds.size() + " 条旧门店授权");
            log.info("[assignUserStores][目标用户是平台端角色，无需保存门店授权，已清空旧授权，operatorUserId={}, targetUserId={}]",
                    loginUserId, targetUserId);
            scheduleWxBindingSyncAfterCommit(targetUserId);
            return;
        }

        /*
         * 第四步：标准化门店 ID。
         *
         * 处理内容：
         * 1. null 转空集合；
         * 2. 过滤 null；
         * 3. 去重；
         * 4. 保持原有顺序。
         */
        List<Long> storeIds = normalizeStoreIds(reqVO.getStoreIds());
        List<Long> previousStoreIds = userStoreMapper.selectStoreIdsByUserId(targetUserId);

        /*
         * 第五步：校验门店是否存在。
         *
         * 注意：
         * 关闭多租户后，这里只校验门店 ID 是否存在、是否未删除。
         * 不再校验 tenantId。
         */
        if (CollUtil.isNotEmpty(storeIds)) {
            validateStoreIdsExists(storeIds);
        }

        /*
         * 第六步：删除目标用户旧授权。
         *
         * 原逻辑：
         * userStoreMapper.deletePhysicalByTenantIdAndUserId(tenantId, userId);
         *
         * 新逻辑：
         * 关闭多租户后，直接按 user_id 删除。
         */
        userStoreMapper.deletePhysicalByUserId(targetUserId);

        /*
         * 第七步：如果传空数组，表示清空授权。
         */
        if (CollUtil.isEmpty(storeIds)) {
            OperateLogRequestContext.describe(previousStoreIds.isEmpty() ? "NO_CHANGE" : "SUCCESS",
                    "保存用户门店授权：目标用户 " + targetUserId + "，清空门店授权，原关联 "
                            + previousStoreIds.size() + " 家");
            log.info("[assignUserStores][清空用户门店授权，operatorUserId={}, targetUserId={}]",
                    loginUserId, targetUserId);
            scheduleWxBindingSyncAfterCommit(targetUserId);
            return;
        }

        /*
         * 第八步：批量插入新授权。
         *
         * tenantId 固定写入 DEFAULT_TENANT_ID，
         * 只用于兼容旧表结构，不再参与业务过滤。
         */
        List<UserStoreDO> insertList = storeIds.stream()
                .map(storeId -> {
                    UserStoreDO userStore = new UserStoreDO();
                    userStore.setTenantId(DEFAULT_TENANT_ID);
                    userStore.setUserId(targetUserId);
                    userStore.setStoreId(storeId);
                    return userStore;
                })
                .collect(Collectors.toList());

        insertList.forEach(userStoreMapper::insert);
        boolean sameStores = new HashSet<>(previousStoreIds).equals(new HashSet<>(storeIds));
        OperateLogRequestContext.describe(sameStores ? "NO_CHANGE" : "SUCCESS",
                "保存用户门店授权：目标用户 " + targetUserId + "，授权门店数 " + storeIds.size()
                        + (sameStores ? "（与原授权相同，无业务变更）" : "（已更新）"));

        log.info("[assignUserStores][保存用户门店授权成功，operatorUserId={}, targetUserId={}, storeIds={}]",
                loginUserId, targetUserId, storeIds);
        scheduleWxBindingSyncAfterCommit(targetUserId);
    }

    /**
     * 查询当前登录用户已授权门店列表。
     *
     * 规则：
     * 1. 超级管理员：返回所有门店；
     * 2. 门店端角色：返回 system_user_store 授权的门店。
     */
    @Override
    @DataPermission(enable = false)
    public List<UserStoreSimpleRespVO> getLoginAuthorizedStoreList() {
        Long loginUserId = SecurityFrameworkUtils.getLoginUserId();

        if (loginUserId == null) {
            return Collections.emptyList();
        }

        /*
         * 只有超级管理员拥有全部门店权限。
         */
        if (userAdministrationScope.isPlatformOperator()
                && !userAdministrationScope.isStoreScopedPlatformOperator()) {
            return getAllStoreSimpleList();
        }

        List<Long> storeIds = userStoreMapper.selectStoreIdsByUserId(loginUserId);

        if (CollUtil.isEmpty(storeIds)) {
            return Collections.emptyList();
        }

        /*
         * 过滤掉历史脏数据中的无效门店 ID。
         */
        List<Long> validStoreIds = filterExistingStoreIds(storeIds);

        if (CollUtil.isEmpty(validStoreIds)) {
            return Collections.emptyList();
        }

        List<StoreDO> storeList = storeMapper.selectListByIds(validStoreIds);

        /*
         * 按授权表里的 storeIds 顺序排序，
         * 避免前端每次显示顺序变化。
         */
        Map<Long, Integer> orderMap = new HashMap<>();

        for (int i = 0; i < validStoreIds.size(); i++) {
            orderMap.put(validStoreIds.get(i), i);
        }

        storeList.sort(Comparator.comparingInt(store -> orderMap.getOrDefault(store.getId(), Integer.MAX_VALUE)));

        return convertStoreList(storeList);
    }

    /**
     * 判断当前登录用户是否有某个门店权限。
     *
     * 规则：
     * 1. 平台端角色默认有所有门店权限；
     * 2. 门店端角色检查 userId + storeId 授权关系。
     */
    @Override
    public boolean hasGlobalStoreAccess() {
        return userAdministrationScope.isSuperAdministrator();
    }

    @Override
    @DataPermission(enable = false)
    public boolean hasStorePermission(Long storeId) {
        if (storeId == null) {
            return false;
        }

        Long loginUserId = SecurityFrameworkUtils.getLoginUserId();

        if (loginUserId == null) {
            return false;
        }

        if (userAdministrationScope.isPlatformOperator()
                && !userAdministrationScope.isStoreScopedPlatformOperator()) {
            return true;
        }

        return userStoreMapper.existsByUserIdAndStoreId(loginUserId, storeId);
    }

    /**
     * 查询当前登录用户有权限的门店 ID。
     *
     * 规则：
     * 1. 超级管理员返回所有门店 ID；
     * 2. 门店端角色返回授权门店 ID。
     */
    @Override
    @DataPermission(enable = false)
    public List<Long> getLoginAuthorizedStoreIds() {
        Long loginUserId = SecurityFrameworkUtils.getLoginUserId();

        if (loginUserId == null) {
            return Collections.emptyList();
        }

        if (userAdministrationScope.isPlatformOperator()
                && !userAdministrationScope.isStoreScopedPlatformOperator()) {
            return getAllExistingStoreIds();
        }

        List<Long> storeIds = userStoreMapper.selectStoreIdsByUserId(loginUserId);

        if (CollUtil.isEmpty(storeIds)) {
            return Collections.emptyList();
        }

        return filterExistingStoreIds(storeIds);
    }

    /**
     * 判断指定用户是否平台端角色。
     *
     * 平台端角色统一以 RoleCodeEnum 的平台层定义为准：
     * 1. super_admin；
     * 2. tenant_admin；
     * 3. crm_admin；
     * 4. platform_admin；
     * 5. platform_staff。
     *
     * 只要用户拥有任意一个平台端角色，就认为拥有所有门店权限。
     */
    private boolean hasEnabledRole(Long userId, String code) {
        Set<Long> roleIds = permissionService.getUserRoleIdListByUserId(userId);
        if (CollUtil.isEmpty(roleIds)) return false;
        return roleService.getRoleList(roleIds).stream().anyMatch(role -> role != null
                && Objects.equals(role.getStatus(), CommonStatusEnum.ENABLE.getStatus())
                && code.equals(StrUtil.trim(role.getCode())));
    }

    @Override
    @DataPermission(enable = false)
    public boolean isPlatformRoleUser(Long userId) {
        if (userId == null) {
            return false;
        }

        Set<Long> roleIds = permissionService.getUserRoleIdListByUserId(userId);

        if (CollUtil.isEmpty(roleIds)) {
            return false;
        }

        List<RoleDO> roleList = roleService.getRoleList(roleIds);

        if (CollUtil.isEmpty(roleList)) {
            return false;
        }

        for (RoleDO role : roleList) {
            if (role == null) {
                continue;
            }

            /*
             * 如果角色被禁用，则不参与判断。
             */
            if (!Objects.equals(CommonStatusEnum.ENABLE.getStatus(), role.getStatus())) {
                continue;
            }

            String roleCode = StrUtil.trim(role.getCode());

            if (StrUtil.isBlank(roleCode)) {
                continue;
            }

            if (RoleCodeEnum.isPlatformLayerRole(roleCode)) {
                return true;
            }
        }

        return false;
    }

    /**
     * 标准化门店 ID 集合。
     *
     * 处理内容：
     * 1. null 转空集合；
     * 2. 过滤 null；
     * 3. 去重；
     * 4. 保持原有顺序。
     */
    private List<Long> normalizeStoreIds(List<Long> storeIds) {
        if (CollUtil.isEmpty(storeIds)) {
            return Collections.emptyList();
        }

        return storeIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * 校验门店 ID 是否全部存在。
     *
     * 如果存在无效门店 ID，会打印出具体无效 ID，
     * 这样排查问题会比单纯抛 STORE_NOT_EXISTS 清楚很多。
     */
    private void validateStoreIdsExists(List<Long> storeIds) {
        if (CollUtil.isEmpty(storeIds)) {
            return;
        }

        List<Long> validStoreIds = filterExistingStoreIds(storeIds);

        if (validStoreIds.size() == storeIds.size()) {
            return;
        }

        Set<Long> validStoreIdSet = new HashSet<>(validStoreIds);

        List<Long> invalidStoreIds = storeIds.stream()
                .filter(storeId -> !validStoreIdSet.contains(storeId))
                .collect(Collectors.toList());

        log.info("[validateStoreIdsExists][存在无效门店ID，storeIds={}, validStoreIds={}, invalidStoreIds={}]",
                storeIds, validStoreIds, invalidStoreIds);

        throw exception(STORE_NOT_EXISTS);
    }

    /**
     * 过滤出真实存在的门店 ID。
     *
     * 说明：
     * 1. 这里不根据 tenantId 过滤；
     * 2. 只根据门店表实际存在的数据过滤；
     * 3. 可以避免 system_user_store 中存在历史脏数据时影响前端授权页面。
     */
    private List<Long> filterExistingStoreIds(List<Long> storeIds) {
        if (CollUtil.isEmpty(storeIds)) {
            return Collections.emptyList();
        }

        List<Long> normalizedStoreIds = normalizeStoreIds(storeIds);

        if (CollUtil.isEmpty(normalizedStoreIds)) {
            return Collections.emptyList();
        }

        List<StoreDO> storeList = storeMapper.selectListByIds(normalizedStoreIds);

        if (CollUtil.isEmpty(storeList)) {
            return Collections.emptyList();
        }

        Set<Long> existingStoreIdSet = storeList.stream()
                .filter(Objects::nonNull)
                .map(StoreDO::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        return normalizedStoreIds.stream()
                .filter(existingStoreIdSet::contains)
                .collect(Collectors.toList());
    }

    /**
     * 查询所有有效门店 ID。
     *
     * 平台端角色会用到。
     */
    private List<Long> getAllExistingStoreIds() {
        List<StoreDO> storeList = storeMapper.selectSimpleList();

        if (CollUtil.isEmpty(storeList)) {
            return Collections.emptyList();
        }

        return storeList.stream()
                .filter(Objects::nonNull)
                .map(StoreDO::getId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * 门店 DO 转简单 VO。
     */
    private List<UserStoreSimpleRespVO> convertStoreList(List<StoreDO> storeList) {
        if (CollUtil.isEmpty(storeList)) {
            return Collections.emptyList();
        }

        return storeList.stream()
                .filter(Objects::nonNull)
                .map(store -> {
                    UserStoreSimpleRespVO respVO = new UserStoreSimpleRespVO();
                    respVO.setId(store.getId());
                    respVO.setName(store.getName());
                    respVO.setCode(store.getCode());
                    respVO.setAddress(store.getAddress());
                    respVO.setProvince(store.getProvince());
                    respVO.setCity(store.getCity());
                    respVO.setDeptId(store.getDeptId());
                    return respVO;
                })
                .collect(Collectors.toList());
    }

    /**
     * 门店授权事务提交成功以后再同步微信绑定。
     *
     * <p>这样既能确保同步查询到最终授权数据，也能避免微信同步异常把门店授权事务标记为回滚。</p>
     */
    private void scheduleWxBindingSyncAfterCommit(Long userId) {
        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    syncWxBindingsQuietly(userId);
                }
            });
            return;
        }
        syncWxBindingsQuietly(userId);
    }

    /**
     * 门店授权保存后，同步已经完成公众号绑定的用户。
     *
     * <p>微信绑定同步失败不能影响门店授权主流程，因此这里只记录日志；管理员还可以在
     * “飞房预警 -> 微信绑定”页面点击“同步门店”再次执行。</p>
     */
    private void syncWxBindingsQuietly(Long userId) {
        try {
            int storeCount = wxOfficialAccountService.syncUserStoreBindings(userId);
            log.info("[syncWxBindingsQuietly][微信服务号多店绑定同步完成 userId={} storeCount={}]", userId, storeCount);
        } catch (Exception ex) {
            log.warn("[syncWxBindingsQuietly][微信服务号多店绑定同步失败，不影响门店授权 userId={} reason={}]",
                    userId, ex.getMessage(), ex);
        }
    }

}
