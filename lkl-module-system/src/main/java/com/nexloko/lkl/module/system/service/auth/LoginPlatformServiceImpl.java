package com.nexloko.lkl.module.system.service.auth;

import cn.hutool.core.collection.CollUtil;
import com.nexloko.lkl.framework.common.enums.CommonStatusEnum;
import com.nexloko.lkl.framework.datapermission.core.annotation.DataPermission;
import com.nexloko.lkl.module.system.dal.dataobject.permission.RoleDO;
import com.nexloko.lkl.module.system.enums.auth.LoginPlatformTypeEnum;
import com.nexloko.lkl.module.system.enums.permission.RoleCodeEnum;
import com.nexloko.lkl.module.system.service.auth.dto.LoginPlatformRespDTO;
import com.nexloko.lkl.module.system.service.permission.PermissionService;
import com.nexloko.lkl.module.system.service.permission.RoleService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 登录平台识别 Service 实现。
 *
 * <p>
 * 作用：
 * </p>
 *
 * <pre>
 * 登录成功后，根据当前登录账号拥有的角色，判断应该进入哪个后台：
 *
 * 1. 平台管理端
 *    - super_admin
 *    - tenant_admin
 *    - crm_admin
 *    - platform_admin
 *    - platform_staff
 *
 * 2. 门锁 / 门店系统
 *    - store_admin
 *    - store_manager
 *    - store_staff
 * </pre>
 *
 * <p>
 * 判断原则：
 * </p>
 *
 * <pre>
 * 1. 平台角色优先。
 *    如果用户同时拥有平台角色和门店角色，优先进入平台管理端。
 *
 * 2. 没有角色时，默认进入门店管理端。
 *    因为平台管理端权限更高，不能随便默认进入平台管理端。
 *
 * 3. 只识别启用状态的角色。
 *    被禁用的角色不会参与登录平台判断。
 * </pre>
 */
@Service
@Slf4j
public class LoginPlatformServiceImpl implements LoginPlatformService {

    @Resource
    private PermissionService permissionService;

    @Resource
    private RoleService roleService;

    @Override
    @DataPermission(enable = false)
    public LoginPlatformRespDTO getLoginPlatform(Long userId) {
        LoginPlatformTypeEnum platformTypeEnum = resolvePlatformType(userId);
        return buildResp(platformTypeEnum);
    }

    /**
     * 根据用户角色解析登录平台类型。
     *
     * @param userId 用户 ID
     * @return 登录平台类型
     */
    private LoginPlatformTypeEnum resolvePlatformType(Long userId) {
        if (userId == null) {
            log.info("[resolvePlatformType][用户ID为空，默认进入门店管理端]");
            return LoginPlatformTypeEnum.STORE;
        }

        Set<Long> roleIds = permissionService.getUserRoleIdListByUserId(userId);
        if (CollUtil.isEmpty(roleIds)) {
            log.info("[resolvePlatformType][用户({})没有绑定角色，默认进入门店管理端]", userId);
            return LoginPlatformTypeEnum.STORE;
        }

        List<RoleDO> roleList = roleService.getRoleList(roleIds);
        if (CollUtil.isEmpty(roleList)) {
            log.info("[resolvePlatformType][用户({})角色ID({})没有查询到有效角色，默认进入门店管理端]", userId, roleIds);
            return LoginPlatformTypeEnum.STORE;
        }

        Set<String> roleCodes = buildEnabledRoleCodeSet(roleList);

        if (CollUtil.isEmpty(roleCodes)) {
            log.info("[resolvePlatformType][用户({})没有启用状态的角色，默认进入门店管理端]", userId);
            return LoginPlatformTypeEnum.STORE;
        }

        /*
         * 一、优先判断平台层角色。
         *
         * 只要拥有以下任意角色，就进入平台管理端：
         * 1. super_admin
         * 2. tenant_admin
         * 3. crm_admin
         * 4. platform_admin
         * 5. platform_staff
         *
         * 注意：
         * 如果一个用户同时拥有平台角色和门店角色，优先进入平台管理端。
         */
        if (RoleCodeEnum.hasPlatformLayerRole(roleCodes)) {
            log.info("[resolvePlatformType][用户({})角色({})识别为平台管理端]", userId, roleCodes);
            return LoginPlatformTypeEnum.PLATFORM;
        }

        /*
         * 二、再判断门店层角色。
         *
         * 拥有以下任意角色，就进入门锁 / 门店系统：
         * 1. store_admin
         * 2. store_manager
         * 3. store_staff
         */
        if (RoleCodeEnum.hasStoreLayerRole(roleCodes)) {
            log.info("[resolvePlatformType][用户({})角色({})识别为门店管理端]", userId, roleCodes);
            return LoginPlatformTypeEnum.STORE;
        }

        /*
         * 三、未知角色默认进入门店端。
         *
         * 原因：
         * 平台管理端权限更高，不能因为未知角色就误判进入平台管理端。
         */
        log.info("[resolvePlatformType][用户({})角色({})没有匹配到平台/门店角色，默认进入门店管理端]", userId, roleCodes);
        return LoginPlatformTypeEnum.STORE;
    }

    /**
     * 构建启用状态的角色编码集合。
     *
     * @param roleList 角色列表
     * @return 启用状态的角色编码集合
     */
    private Set<String> buildEnabledRoleCodeSet(List<RoleDO> roleList) {
        Set<String> roleCodes = new HashSet<>();

        if (CollUtil.isEmpty(roleList)) {
            return roleCodes;
        }

        for (RoleDO role : roleList) {
            if (role == null) {
                continue;
            }

            /*
             * 只识别启用状态的角色。
             *
             * 禁用角色不参与平台判断。
             */
            if (!CommonStatusEnum.ENABLE.getStatus().equals(role.getStatus())) {
                continue;
            }

            String roleCode = role.getCode();
            if (roleCode == null) {
                continue;
            }

            roleCode = roleCode.trim();
            if (roleCode.length() == 0) {
                continue;
            }

            roleCodes.add(roleCode);
        }

        return roleCodes;
    }

    /**
     * 构建登录平台响应 DTO。
     *
     * @param platformTypeEnum 登录平台枚举
     * @return 登录平台响应 DTO
     */
    private LoginPlatformRespDTO buildResp(LoginPlatformTypeEnum platformTypeEnum) {
        if (platformTypeEnum == null) {
            platformTypeEnum = LoginPlatformTypeEnum.STORE;
        }

        return LoginPlatformRespDTO.builder()
                .platformType(platformTypeEnum.getType())
                .platformName(platformTypeEnum.getName())
                .platformLabel(platformTypeEnum.getLabel())
                .homePath(platformTypeEnum.getHomePath())
                .internalPlatform(platformTypeEnum.getInternalPlatform())
                .clientPlatform(platformTypeEnum.getClientPlatform())
                .build();
    }

}