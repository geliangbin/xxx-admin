package com.nexloko.lkl.module.system.service.user;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.enums.CommonStatusEnum;
import com.nexloko.lkl.framework.common.enums.UserTypeEnum;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.collection.CollectionUtils;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.common.util.validation.ValidationUtils;
import com.nexloko.lkl.framework.datapermission.core.util.DataPermissionUtils;
import com.nexloko.lkl.module.infra.api.config.ConfigApi;
import com.nexloko.lkl.module.system.controller.admin.auth.vo.AuthRegisterReqVO;
import com.nexloko.lkl.module.system.controller.admin.user.vo.profile.UserProfileUpdatePasswordReqVO;
import com.nexloko.lkl.module.system.controller.admin.user.vo.profile.UserProfileUpdateReqVO;
import com.nexloko.lkl.module.system.controller.admin.user.vo.user.UserImportExcelVO;
import com.nexloko.lkl.module.system.controller.admin.user.vo.user.UserImportRespVO;
import com.nexloko.lkl.module.system.controller.admin.user.vo.user.UserPageReqVO;
import com.nexloko.lkl.module.system.controller.admin.user.vo.user.UserSaveReqVO;
import com.nexloko.lkl.module.system.dal.dataobject.permission.RoleDO;
import com.nexloko.lkl.module.system.dal.dataobject.dept.DeptDO;
import com.nexloko.lkl.module.system.dal.dataobject.dept.UserPostDO;
import com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO;
import com.nexloko.lkl.module.system.dal.mysql.dept.UserPostMapper;
import com.nexloko.lkl.module.system.dal.mysql.user.AdminUserMapper;
import com.nexloko.lkl.module.system.enums.permission.RoleCodeEnum;
import com.nexloko.lkl.module.system.service.dept.DeptService;
import com.nexloko.lkl.module.system.service.dept.PostService;
import com.nexloko.lkl.module.system.service.oauth2.OAuth2TokenService;
import com.nexloko.lkl.module.system.service.permission.PermissionService;
import com.nexloko.lkl.module.system.service.permission.RoleService;
import com.nexloko.lkl.module.system.service.tenant.TenantService;
import com.google.common.annotations.VisibleForTesting;
import com.mzt.logapi.context.LogRecordContext;
import com.mzt.logapi.service.impl.DiffParseFunction;
import com.mzt.logapi.starter.annotation.LogRecord;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import javax.validation.ConstraintViolationException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.framework.common.util.collection.CollectionUtils.*;
import static com.nexloko.lkl.module.system.enums.ErrorCodeConstants.*;
import static com.nexloko.lkl.module.system.enums.LogRecordConstants.*;

/**
 * 后台用户 Service 实现类
 *
 * @author jack
 */
@Service("adminUserService")
@Slf4j
public class AdminUserServiceImpl implements AdminUserService {

    static final String USER_INIT_PASSWORD_KEY = "system.user.init-password";

    static final String USER_REGISTER_ENABLED_KEY = "system.user.register-enabled";

    @Resource
    private AdminUserMapper userMapper;

    @Resource
    private DeptService deptService;
    @Resource
    private PostService postService;
    @Resource
    private PermissionService permissionService;
    @Resource
    private RoleService roleService;
    @Resource
    private PasswordEncoder passwordEncoder;
    @Resource
    @Lazy // 延迟，避免循环依赖报错
    private TenantService tenantService;
    @Resource
    @Lazy // 懒加载，避免循环依赖
    private OAuth2TokenService oauth2TokenService;

    @Resource
    private UserPostMapper userPostMapper;

    @Resource
    private ConfigApi configApi;

    @Resource
    @Lazy
    private UserAdministrationScope administrationScope;

    @Override
    @Transactional(rollbackFor = Exception.class)
    @LogRecord(type = SYSTEM_USER_TYPE, subType = SYSTEM_USER_CREATE_SUB_TYPE, bizNo = "{{#user.id}}",
            success = SYSTEM_USER_CREATE_SUCCESS)
    public Long createUser(UserSaveReqVO createReqVO) {
        if (createReqVO.getId() != null) {
            throw new ServiceException(400, "新增用户不能指定用户编号");
        }
        administrationScope.validateSave(createReqVO);
        // 1.1 校验账户配合
        tenantService.handleTenantInfo(tenant -> {
            long count = userMapper.selectCount();
            if (count >= tenant.getAccountCount()) {
                throw exception(USER_COUNT_MAX, tenant.getAccountCount());
            }
        });
        // 1.2 校验正确性
        validateUserForCreateOrUpdate(null, createReqVO.getUsername(),
                createReqVO.getMobile(), createReqVO.getEmail(), createReqVO.getDeptId(), createReqVO.getPostIds());
        // 2.1 插入用户
        AdminUserDO user = BeanUtils.toBean(createReqVO, AdminUserDO.class);
        user.setStatus(CommonStatusEnum.ENABLE.getStatus()); // 默认开启
        user.setPassword(encodePassword(createReqVO.getPassword())); // 加密密码
        userMapper.insert(user);
        // 2.2 插入关联岗位
        if (CollectionUtil.isNotEmpty(user.getPostIds())) {
            userPostMapper.insertBatch(convertList(user.getPostIds(),
                    postId -> new UserPostDO().setUserId(user.getId()).setPostId(postId)));
        }

        // 用户、角色和门店共用同一个 Spring 事务，任何授权失败均回滚新用户。
        administrationScope.saveAssignments(user.getId(), createReqVO);
        // 3. 记录操作日志上下文
        LogRecordContext.putVariable("user", user);
        return user.getId();
    }

    @Override
    public Long registerUser(AuthRegisterReqVO registerReqVO) {
        // 1.1 校验是否开启注册
        if (ObjUtil.notEqual(configApi.getConfigValueByKey(USER_REGISTER_ENABLED_KEY), "true")) {
            throw exception(USER_REGISTER_DISABLED);
        }
        // 1.2 校验账户配合
        tenantService.handleTenantInfo(tenant -> {
            long count = userMapper.selectCount();
            if (count >= tenant.getAccountCount()) {
                throw exception(USER_COUNT_MAX, tenant.getAccountCount());
            }
        });
        // 1.3 校验正确性
        validateUserForCreateOrUpdate(null, registerReqVO.getUsername(), null, null, null, null);

        // 2. 插入用户
        AdminUserDO user = BeanUtils.toBean(registerReqVO, AdminUserDO.class);
        user.setStatus(CommonStatusEnum.ENABLE.getStatus()); // 默认开启
        user.setPassword(encodePassword(registerReqVO.getPassword())); // 加密密码
        userMapper.insert(user);
        return user.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @LogRecord(type = SYSTEM_USER_TYPE, subType = SYSTEM_USER_UPDATE_SUB_TYPE, bizNo = "{{#updateReqVO.id}}",
            success = SYSTEM_USER_UPDATE_SUCCESS)
    public void updateUser(UserSaveReqVO updateReqVO) {
        administrationScope.assertManageable(updateReqVO.getId());
        administrationScope.validateSave(updateReqVO);
        updateReqVO.setPassword(null); // 特殊：此处不更新密码
        // 1. 校验正确性
        AdminUserDO oldUser = validateUserForCreateOrUpdate(updateReqVO.getId(), updateReqVO.getUsername(),
                updateReqVO.getMobile(), updateReqVO.getEmail(), updateReqVO.getDeptId(), updateReqVO.getPostIds());

        // 2.1 更新用户
        AdminUserDO updateObj = BeanUtils.toBean(updateReqVO, AdminUserDO.class);
        userMapper.updateById(updateObj);
        // 2.2 更新岗位
        updateUserPost(updateReqVO, updateObj);
        administrationScope.saveAssignments(updateObj.getId(), updateReqVO);

        // 3. 记录操作日志上下文
        LogRecordContext.putVariable(DiffParseFunction.OLD_OBJECT, BeanUtils.toBean(oldUser, UserSaveReqVO.class));
        LogRecordContext.putVariable("user", oldUser);
    }

    private void updateUserPost(UserSaveReqVO reqVO, AdminUserDO updateObj) {
        Long userId = reqVO.getId();
        Set<Long> dbPostIds = convertSet(userPostMapper.selectListByUserId(userId), UserPostDO::getPostId);
        // 计算新增和删除的岗位编号
        Set<Long> postIds = CollUtil.emptyIfNull(updateObj.getPostIds());
        Collection<Long> createPostIds = CollUtil.subtract(postIds, dbPostIds);
        Collection<Long> deletePostIds = CollUtil.subtract(dbPostIds, postIds);
        // 执行新增和删除。对于已经授权的岗位，不用做任何处理
        if (!CollectionUtil.isEmpty(createPostIds)) {
            userPostMapper.insertBatch(convertList(createPostIds,
                    postId -> new UserPostDO().setUserId(userId).setPostId(postId)));
        }
        if (!CollectionUtil.isEmpty(deletePostIds)) {
            userPostMapper.deleteByUserIdAndPostId(userId, deletePostIds);
        }
    }

    @Override
    public void updateUserLogin(Long id, String loginIp) {
        userMapper.updateById(new AdminUserDO().setId(id).setLoginIp(loginIp).setLoginDate(LocalDateTime.now()));
    }

    @Override
    public void updateUserProfile(Long id, UserProfileUpdateReqVO reqVO) {
        // 校验正确性
        validateUserExists(id);
        validateEmailUnique(id, reqVO.getEmail());
        validateMobileUnique(id, reqVO.getMobile());
        // 执行更新
        userMapper.updateById(BeanUtils.toBean(reqVO, AdminUserDO.class).setId(id));
    }

    @Override
    public void updateUserPassword(Long id, UserProfileUpdatePasswordReqVO reqVO) {
        // 校验旧密码密码
        validateOldPassword(id, reqVO.getOldPassword());
        // 执行更新
        AdminUserDO updateObj = new AdminUserDO().setId(id);
        updateObj.setPassword(encodePassword(reqVO.getNewPassword())); // 加密密码
        userMapper.updateById(updateObj);
        revokeUserSessions(id);
    }

    @Override
    @LogRecord(type = SYSTEM_USER_TYPE, subType = SYSTEM_USER_UPDATE_PASSWORD_SUB_TYPE, bizNo = "{{#id}}",
            success = SYSTEM_USER_UPDATE_PASSWORD_SUCCESS)
    public void updateUserPassword(Long id, String password) {
        administrationScope.assertManageable(id);
        writeUserPassword(id, password);
    }

    @Override
    @LogRecord(type = SYSTEM_USER_TYPE, subType = SYSTEM_USER_UPDATE_PASSWORD_SUB_TYPE, bizNo = "{{#id}}",
            success = SYSTEM_USER_UPDATE_PASSWORD_SUCCESS)
    public void resetUserPasswordAfterSms(Long id, String password) {
        // 独立于员工管理：调用方已消耗有效短信验证码，不接受前端绕过校验调用。
        writeUserPassword(id, password);
    }

    private void writeUserPassword(Long id, String password) {
        // 1. 校验用户存在
        AdminUserDO user = validateUserExists(id);

        // 2. 更新密码
        AdminUserDO updateObj = new AdminUserDO();
        updateObj.setId(id);
        updateObj.setPassword(encodePassword(password)); // 加密密码
        userMapper.updateById(updateObj);

        // 3. 记录操作日志上下文
        LogRecordContext.putVariable("user", user);
        revokeUserSessions(id);
    }

    @Override
    public void updateUserStatus(Long id, Integer status) {
        administrationScope.assertManageable(id);
        // 校验用户存在
        validateUserExists(id);
        // 更新状态
        AdminUserDO updateObj = new AdminUserDO();
        updateObj.setId(id);
        updateObj.setStatus(status);
        userMapper.updateById(updateObj);

        // 如果是禁用用户，则删除其 Token 信息
        if (CommonStatusEnum.isDisable(status)) {
            revokeUserSessions(id);
        }
    }

    private void revokeUserSessions(Long id) {
        oauth2TokenService.removeAccessToken(id, UserTypeEnum.ADMIN.getValue());
        oauth2TokenService.removeAccessToken(id, UserTypeEnum.MEMBER.getValue());
    }

    @Override
    public void updateUserAvatar(Long id, String avatar) {
        // 校验用户存在
        validateUserExists(id);
        // 更新头像
        AdminUserDO updateObj = new AdminUserDO();
        updateObj.setId(id);
        updateObj.setAvatar(avatar);
        userMapper.updateById(updateObj);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @LogRecord(type = SYSTEM_USER_TYPE, subType = SYSTEM_USER_DELETE_SUB_TYPE, bizNo = "{{#id}}",
            success = SYSTEM_USER_DELETE_SUCCESS)
    public void deleteUser(Long id) {
        administrationScope.assertManageable(id);
        // 1. 校验用户存在
        AdminUserDO user = validateUserExists(id);

        // 2.1 删除用户
        userMapper.deleteById(id);
        // 2.2 删除用户关联数据
        permissionService.processUserDeleted(id);
        administrationScope.removeUserStores(id);
        // 2.3 删除用户岗位
        userPostMapper.deleteByUserId(id);

        // 2.4 删除用户token，使其失效
        oauth2TokenService.removeAccessToken(id, UserTypeEnum.ADMIN.getValue());
        oauth2TokenService.removeAccessToken(id, UserTypeEnum.MEMBER.getValue());


        // 3. 记录操作日志上下文
        LogRecordContext.putVariable("user", user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteUserList(List<Long> ids) {
        ids.forEach(administrationScope::assertManageable);
        // 1. 批量删除用户
        userMapper.deleteByIds(ids);

        // 2. 批量删除用户关联数据
        ids.forEach(id -> {
            permissionService.processUserDeleted(id);
        administrationScope.removeUserStores(id);
            userPostMapper.deleteByUserId(id);
            // 2.4 删除用户token，使其失效
            oauth2TokenService.removeAccessToken(id, UserTypeEnum.ADMIN.getValue());
            oauth2TokenService.removeAccessToken(id, UserTypeEnum.MEMBER.getValue());

        });
    }

    @Override
    public AdminUserDO getUserByUsername(String username) {
        return userMapper.selectByUsername(username);
    }

    @Override
    public AdminUserDO getUserByMobile(String mobile) {
        return userMapper.selectByMobile(mobile);
    }

    @Override
    public PageResult<AdminUserDO> getUserPage(UserPageReqVO reqVO) {
        List<Long> visibleIds = administrationScope.getVisibleUserIds(reqVO.getStoreId());
        if ((visibleIds != null && visibleIds.isEmpty())
                || (reqVO.getUserIds() != null && reqVO.getUserIds().isEmpty())) {
            return PageResult.empty(); // 空范围不能交给 inIfPresent，否则会省略条件并查全量。
        }
        Set<Long> userIds = visibleIds == null ? null : new LinkedHashSet<>(visibleIds);
        if (reqVO.getRoleId() != null) {
            Set<Long> roleUserIds = permissionService.getUserRoleIdListByRoleId(singleton(reqVO.getRoleId()));
            if (CollUtil.isEmpty(roleUserIds)) {
                return PageResult.empty();
            }
            if (userIds == null) {
                userIds = new LinkedHashSet<>(roleUserIds);
            } else {
                userIds.retainAll(roleUserIds);
            }
        }
        if (userIds != null && userIds.isEmpty()) {
            return PageResult.empty();
        }
        Set<Long> finalUserIds = userIds;
        // 门店范围已由显式授权限定，避免旧部门数据权限误伤多门店员工。
        if (!administrationScope.isPlatformOperator() || administrationScope.isStoreScopedPlatformOperator()) {
            return DataPermissionUtils.executeIgnore(() ->
                    userMapper.selectPage(reqVO, getDeptCondition(reqVO.getDeptId()), finalUserIds));
        }
        return userMapper.selectPage(reqVO, getDeptCondition(reqVO.getDeptId()), finalUserIds);
    }

    @Override
    public PageResult<Map<String, Object>> getAppUserPage(UserPageReqVO reqVO) {
        // 分页查询
        PageResult<AdminUserDO> pageResult = getUserPage(reqVO);
        if (CollUtil.isEmpty(pageResult.getList())) {
            return new PageResult<>(pageResult.getTotal());
        }

        // 获取用户角色映射
        Map<Long, String> userRoleMap = getUserRoleMap(pageResult.getList());

        // 过滤角色
        String filterRole = reqVO.getRole();
        List<AdminUserDO> filteredList = pageResult.getList();
        if (StrUtil.isNotBlank(filterRole)) {
            // 小程序端管理员角色：super_admin、platform_admin、store_manager、store_admin
            List<String> adminRoles = Arrays.asList(
                    RoleCodeEnum.SUPER_ADMIN.getCode(),
                    RoleCodeEnum.PLATFORM_ADMIN.getCode(),
                    RoleCodeEnum.store_manager.getCode(),
                    RoleCodeEnum.STORE_ADMIN.getCode()
            );
            
            filteredList = pageResult.getList().stream()
                    .filter(user -> {
                        String userRole = userRoleMap.get(user.getId());
                        // 匹配指定角色的用户
                        if (filterRole.equals(userRole)) {
                            return true;
                        }
                        // 小程序端管理员角色互相兼容，都能在账号管理中查到
                        if (adminRoles.contains(filterRole) && adminRoles.contains(userRole)) {
                            return true;
                        }
                        return false;
                    })
                    .collect(java.util.stream.Collectors.toList());
        }

        // 转换为简化 Map
        List<Map<String, Object>> voList = filteredList.stream()
                .map(user -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("id", user.getId());
                    map.put("username", user.getUsername());
                    map.put("nickname", user.getNickname());
                    map.put("mobile", user.getMobile());
                    String roleCode = userRoleMap.get(user.getId());
                    map.put("role", roleCode);
                    map.put("roleName", getRoleNameByCode(roleCode));
                    map.put("createTime", user.getCreateTime());
                    return map;
                })
                .collect(java.util.stream.Collectors.toList());

        return new PageResult<>(voList, pageResult.getTotal());
    }

    /**
     * 根据角色编码获取角色中文名称
     */
    private String getRoleNameByCode(String roleCode) {
        if (StrUtil.isBlank(roleCode)) {
            return null;
        }
        RoleCodeEnum roleEnum = RoleCodeEnum.getByCode(roleCode);
        return roleEnum != null ? roleEnum.getName() : roleCode;
    }

    /**
     * 获取用户ID到角色标识的映射
     */
    private Map<Long, String> getUserRoleMap(List<AdminUserDO> userList) {
        Map<Long, String> userRoleMap = new HashMap<>();
        List<RoleDO> allRoles = roleService.getRoleList();
        Map<Long, String> roleIdToCodeMap = allRoles.stream()
                .collect(java.util.stream.Collectors.toMap(RoleDO::getId, RoleDO::getCode, (v1, v2) -> v1));

        for (AdminUserDO user : userList) {
            Set<Long> roleIds = permissionService.getUserRoleIdListByUserId(user.getId());
            if (CollUtil.isNotEmpty(roleIds)) {
                Long roleId = roleIds.iterator().next();
                String roleCode = roleIdToCodeMap.get(roleId);
                userRoleMap.put(user.getId(), roleCode);
            }
        }
        return userRoleMap;
    }

    @Override
    public Map<String, Object> getAppUserDetail(Long id, Long storeId) {
        administrationScope.assertReadable(id);
        AdminUserDO user = userMapper.selectById(id);
        if (user == null) {
            throw new RuntimeException("用户不存在");
        }

        // 获取角色
        Set<Long> roleIds = permissionService.getUserRoleIdListByUserId(id);
        String role = null;
        if (CollUtil.isNotEmpty(roleIds)) {
            List<RoleDO> allRoles = roleService.getRoleList();
            Map<Long, String> roleIdToCodeMap = allRoles.stream()
                    .collect(java.util.stream.Collectors.toMap(RoleDO::getId, RoleDO::getCode, (v1, v2) -> v1));
            Long roleId = roleIds.iterator().next();
            role = roleIdToCodeMap.get(roleId);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("id", user.getId());
        result.put("username", user.getUsername());
        result.put("nickname", user.getNickname());
        result.put("mobile", user.getMobile());
        result.put("role", role);
        result.put("roleName", getRoleNameByCode(role));
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateUserRole(Long id, String role, Long storeId) {
        administrationScope.assertManageable(id);
        // 获取用户
        AdminUserDO user = userMapper.selectById(id);
        if (user == null) {
            throw new RuntimeException("用户不存在");
        }

        // 获取角色ID
        List<RoleDO> allRoles = roleService.getRoleList();
        Map<String, Long> roleCodeToIdMap = allRoles.stream()
                .collect(java.util.stream.Collectors.toMap(RoleDO::getCode, RoleDO::getId, (v1, v2) -> v1));
        Long roleId = roleCodeToIdMap.get(role);
        if (roleId == null) {
            throw new RuntimeException("角色不存在");
        }

        // 一次替换角色；不先清空，避免新角色校验失败时丢失原授权。
        permissionService.assignUserRole(id, Collections.singleton(roleId));
    }

    @Override
    public void assignUserRole(Long userId, String roleCode) {
        // 获取角色ID
        List<RoleDO> allRoles = roleService.getRoleList();
        Map<String, Long> roleCodeToIdMap = allRoles.stream()
                .collect(java.util.stream.Collectors.toMap(RoleDO::getCode, RoleDO::getId, (v1, v2) -> v1));
        Long roleId = roleCodeToIdMap.get(roleCode);
        if (roleId == null) {
            throw new RuntimeException("角色不存在: " + roleCode);
        }

        // 分配角色
        permissionService.assignUserRole(userId, Collections.singleton(roleId));
    }

    @Override
    public AdminUserDO getUser(Long id) {
        return userMapper.selectById(id);
    }

    @Override
    public List<AdminUserDO> getUserListByDeptIds(Collection<Long> deptIds) {
        if (CollUtil.isEmpty(deptIds)) {
            return Collections.emptyList();
        }
        return userMapper.selectListByDeptIds(deptIds);
    }

    @Override
    public List<AdminUserDO> getUserListByPostIds(Collection<Long> postIds) {
        if (CollUtil.isEmpty(postIds)) {
            return Collections.emptyList();
        }
        Set<Long> userIds = convertSet(userPostMapper.selectListByPostIds(postIds), UserPostDO::getUserId);
        if (CollUtil.isEmpty(userIds)) {
            return Collections.emptyList();
        }
        return userMapper.selectByIds(userIds);
    }

    @Override
    public List<AdminUserDO> getUserList(Collection<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return Collections.emptyList();
        }
        return userMapper.selectByIds(ids);
    }

    @Override
    public void validateUserList(Collection<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return;
        }
        // 获得岗位信息
        List<AdminUserDO> users = userMapper.selectByIds(ids);
        Map<Long, AdminUserDO> userMap = CollectionUtils.convertMap(users, AdminUserDO::getId);
        // 校验
        ids.forEach(id -> {
            AdminUserDO user = userMap.get(id);
            if (user == null) {
                throw exception(USER_NOT_EXISTS);
            }
            if (!CommonStatusEnum.ENABLE.getStatus().equals(user.getStatus())) {
                throw exception(USER_IS_DISABLE, user.getNickname());
            }
        });
    }

    @Override
    public List<AdminUserDO> getUserListByNickname(String nickname) {
        return userMapper.selectListByNickname(nickname);
    }

    /**
     * 获得部门条件：查询指定部门的子部门编号们，包括自身
     *
     * @param deptId 部门编号
     * @return 部门编号集合
     */
    private Set<Long> getDeptCondition(Long deptId) {
        if (deptId == null) {
            return Collections.emptySet();
        }
        Set<Long> deptIds = convertSet(deptService.getChildDeptList(deptId), DeptDO::getId);
        deptIds.add(deptId); // 包括自身
        return deptIds;
    }

    private AdminUserDO validateUserForCreateOrUpdate(Long id, String username, String mobile, String email,
                                               Long deptId, Set<Long> postIds) {
        // 关闭数据权限，避免因为没有数据权限，查询不到数据，进而导致唯一校验不正确
        return DataPermissionUtils.executeIgnore(() -> {
            // 校验用户存在
            AdminUserDO user = validateUserExists(id);
            // 校验用户名唯一
            validateUsernameUnique(id, username);
            // 校验手机号唯一
            validateMobileUnique(id, mobile);
            // 校验邮箱唯一
            validateEmailUnique(id, email);
            // 校验部门处于开启状态
            deptService.validateDeptList(CollectionUtils.singleton(deptId));
            // 校验岗位处于开启状态
            postService.validatePostList(postIds);
            return user;
        });
    }

    @VisibleForTesting
    AdminUserDO validateUserExists(Long id) {
        if (id == null) {
            return null;
        }
        AdminUserDO user = userMapper.selectById(id);
        if (user == null) {
            throw exception(USER_NOT_EXISTS);
        }
        return user;
    }

    @VisibleForTesting
    void validateUsernameUnique(Long id, String username) {
        if (StrUtil.isBlank(username)) {
            return;
        }
        AdminUserDO user = userMapper.selectByUsername(username);
        if (user == null) {
            return;
        }
        // 如果 id 为空，说明不用比较是否为相同 id 的用户
        if (id == null) {
            throw exception(USER_USERNAME_EXISTS);
        }
        if (!user.getId().equals(id)) {
            throw exception(USER_USERNAME_EXISTS);
        }
    }

    @VisibleForTesting
    void validateEmailUnique(Long id, String email) {
        if (StrUtil.isBlank(email)) {
            return;
        }
        AdminUserDO user = userMapper.selectByEmail(email);
        if (user == null) {
            return;
        }
        // 如果 id 为空，说明不用比较是否为相同 id 的用户
        if (id == null) {
            throw exception(USER_EMAIL_EXISTS);
        }
        if (!user.getId().equals(id)) {
            throw exception(USER_EMAIL_EXISTS);
        }
    }

    @VisibleForTesting
    void validateMobileUnique(Long id, String mobile) {
        if (StrUtil.isBlank(mobile)) {
            return;
        }
        AdminUserDO user = userMapper.selectByMobile(mobile);
        if (user == null) {
            return;
        }
        // 如果 id 为空，说明不用比较是否为相同 id 的用户
        if (id == null) {
            throwMobileExistsException(mobile, user);
        }
        if (!user.getId().equals(id)) {
            throwMobileExistsException(mobile, user);
        }
    }

    /**
     * 手机号重复时，提示该手机号已经在哪个门店 / 部门下存在。
     *
     * <p>当前用户与门店通过 system_dept 归属关系关联，前端新增账号选择的“归属酒店”本质上就是 deptId，
     * 所以这里优先展示部门名称。若旧数据未维护部门，则兜底展示已存在账号。</p>
     */
    private void throwMobileExistsException(String mobile, AdminUserDO existUser) {
        String locationText = buildMobileExistsLocationText(existUser);
        throw exception(
                USER_MOBILE_EXISTS.getCode(),
                "手机号【" + mobile + "】已经存在" + locationText + "，请勿重复添加"
        );
    }

    private String buildMobileExistsLocationText(AdminUserDO existUser) {
        if (existUser == null) {
            return "";
        }

        Long deptId = existUser.getDeptId();
        if (deptId != null) {
            try {
                DeptDO dept = deptService.getDept(deptId);
                if (dept != null && StrUtil.isNotBlank(dept.getName())) {
                    return "，存在门店/部门：【" + dept.getName() + "】";
                }
            } catch (Exception ignored) {
                // 查询部门名称失败时，不影响主流程，继续走下面的兜底提示。
            }
            return "，存在门店/部门ID：【" + deptId + "】";
        }

        if (StrUtil.isNotBlank(existUser.getUsername())) {
            return "，已存在账号：【" + existUser.getUsername() + "】";
        }
        return "";
    }

    /**
     * 校验旧密码
     * @param id          用户 id
     * @param oldPassword 旧密码
     */
    @VisibleForTesting
    void validateOldPassword(Long id, String oldPassword) {
        AdminUserDO user = userMapper.selectById(id);
        if (user == null) {
            throw exception(USER_NOT_EXISTS);
        }
        if (!isPasswordMatch(oldPassword, user.getPassword())) {
            throw exception(USER_PASSWORD_FAILED);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class) // 添加事务，异常则回滚所有导入
    public UserImportRespVO importUserList(List<UserImportExcelVO> importUsers, boolean isUpdateSupport) {
        // The legacy spreadsheet has no complete role/store grants; only the global operator may use it.
        administrationScope.assertSuperAdministrator();
        // 1.1 参数校验
        if (CollUtil.isEmpty(importUsers)) {
            throw exception(USER_IMPORT_LIST_IS_EMPTY);
        }
        // 1.2 初始化密码不能为空
        String initPassword = configApi.getConfigValueByKey(USER_INIT_PASSWORD_KEY);
        if (StrUtil.isEmpty(initPassword)) {
            throw exception(USER_IMPORT_INIT_PASSWORD);
        }

        // 2. 遍历，逐个创建 or 更新
        UserImportRespVO respVO = UserImportRespVO.builder().createUsernames(new ArrayList<>())
                .updateUsernames(new ArrayList<>()).failureUsernames(new LinkedHashMap<>()).build();
        AtomicInteger index = new AtomicInteger(1);
        importUsers.forEach(importUser -> {
            int currentIndex = index.getAndIncrement();
            // 2.1.1 校验字段是否符合要求
            try {
                ValidationUtils.validate(BeanUtils.toBean(importUser, UserSaveReqVO.class).setPassword(initPassword));
            } catch (ConstraintViolationException ex) {
                String key = StrUtil.blankToDefault(importUser.getUsername(), "第 " + currentIndex + " 行");
                respVO.getFailureUsernames().put(key, ex.getMessage());
                return;
            }
            // 2.1.2 校验，判断是否有不符合的原因
            try {
                validateUserForCreateOrUpdate(null, null, importUser.getMobile(), importUser.getEmail(),
                        importUser.getDeptId(), null);
            } catch (ServiceException ex) {
                respVO.getFailureUsernames().put(importUser.getUsername(), ex.getMessage());
                return;
            }

            // 2.2.1 判断如果不存在，在进行插入
            AdminUserDO existUser = userMapper.selectByUsername(importUser.getUsername());
            if (existUser == null) {
                userMapper.insert(BeanUtils.toBean(importUser, AdminUserDO.class)
                        .setPassword(encodePassword(initPassword)).setPostIds(new HashSet<>())); // 设置默认密码及空岗位编号数组
                respVO.getCreateUsernames().add(importUser.getUsername());
                return;
            }
            // 2.2.2 如果存在，判断是否允许更新
            if (!isUpdateSupport) {
                respVO.getFailureUsernames().put(importUser.getUsername(), USER_USERNAME_EXISTS.getMsg());
                return;
            }
            AdminUserDO updateUser = BeanUtils.toBean(importUser, AdminUserDO.class);
            updateUser.setId(existUser.getId());
            userMapper.updateById(updateUser);
            respVO.getUpdateUsernames().add(importUser.getUsername());
        });
        return respVO;
    }

    @Override
    public List<AdminUserDO> getUserListByStatus(Integer status) {
        return userMapper.selectListByStatus(status);
    }

    @Override
    public boolean isPasswordMatch(String rawPassword, String encodedPassword) {
        return passwordEncoder.matches(rawPassword, encodedPassword);
    }

    /**
     * 对密码进行加密
     *
     * @param password 密码
     * @return 加密后的密码
     */
    private String encodePassword(String password) {
        return passwordEncoder.encode(password);
    }

}