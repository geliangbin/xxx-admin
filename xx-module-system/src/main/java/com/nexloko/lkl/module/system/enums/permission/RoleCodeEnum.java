package com.nexloko.lkl.module.system.enums.permission;

import com.nexloko.lkl.framework.common.util.object.ObjectUtils;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/**
 * 角色标识枚举。
 *
 * <p>
 * 注意：
 * </p>
 *
 * <pre>
 * 1. 原有角色不能删除：
 *    - super_admin
 *    - tenant_admin
 *    - crm_admin
 *
 * 2. 新增平台 / 门店角色：
 *    - platform_admin
 *    - platform_staff
 *    - store_admin
 *    - store_manager
 *    - store_staff
 *
 * 3. 当前登录端区分：
 *    - 平台管理端：super_admin / tenant_admin / crm_admin / platform_admin / platform_staff
 *    - 门锁 / 门店系统：store_admin / store_manager / store_staff
 * </pre>
 */
@Getter
@AllArgsConstructor
public enum RoleCodeEnum {

    /**
     * 超级管理员。
     *
     * 原有角色，不能删除。
     * 系统最高权限，属于平台层。
     */
    SUPER_ADMIN(
            "super_admin",
            "超级管理员",
            RoleLayerEnum.PLATFORM,
            RoleLevelEnum.SUPER_ADMIN
    ),

    /**
     * 物业管理员。
     *
     * 原有角色，不能删除。
     * 历史代码中很多地方可能还在引用 TENANT_ADMIN。
     *
     * 现在虽然去掉了传统多租户概念，
     * 但为了兼容历史代码，这个角色继续保留。
     *
     * 当前归类：
     * - 平台层
     * - 管理员级别
     */
    TENANT_ADMIN(
            "tenant_admin",
            "物业管理员",
            RoleLayerEnum.PLATFORM,
            RoleLevelEnum.ADMIN
    ),

    /**
     * CRM 管理员。
     *
     * 原有角色，不能删除。
     * CRM 系统专用角色。
     *
     * 当前先归到平台层，避免登录平台判断时无法识别。
     */
    CRM_ADMIN(
            "crm_admin",
            "CRM 管理员",
            RoleLayerEnum.PLATFORM,
            RoleLevelEnum.ADMIN
    ),

    /**
     * 平台管理员。
     *
     * 公司内部平台管理员，属于平台层。
     */
    PLATFORM_ADMIN(
            "platform_admin",
            "平台管理员",
            RoleLayerEnum.PLATFORM,
            RoleLevelEnum.ADMIN
    ),

    /**
     * 平台员工。
     *
     * 公司内部平台普通员工，属于平台层。
     */
    PLATFORM_STAFF(
            "platform_staff",
            "平台员工",
            RoleLayerEnum.PLATFORM,
            RoleLevelEnum.STAFF
    ),

    /**
     * 门店管理员。
     *
     * 具体门店管理员，属于门店层。
     */
    STORE_ADMIN(
            "store_admin",
            "门店管理员",
            RoleLayerEnum.STORE,
            RoleLevelEnum.ADMIN
    ),

    /**
     * 酒店管理员。
     *
     * 兼容当前数据库/角色管理中的角色编码：store_manager。
     * 该角色属于门锁 / 门店系统，登录后进入门锁 / 门店管理端。
     *
     * 注意：
     * 这里按照现有角色编码使用 store_manager，保持和数据库一致。
     */
    store_manager(
            "store_manager",
            "酒店管理员",
            RoleLayerEnum.STORE,
            RoleLevelEnum.ADMIN
    ),

    /**
     * 门店员工。
     *
     * 具体门店普通员工，属于门店层。
     */
    STORE_STAFF(
            "store_staff",
            "门店员工",
            RoleLayerEnum.STORE,
            RoleLevelEnum.STAFF
    );

    /**
     * 角色编码。
     */
    private final String code;

    /**
     * 角色名称。
     */
    private final String name;

    /**
     * 角色所属层级。
     */
    private final RoleLayerEnum layer;

    /**
     * 角色级别。
     */
    private final RoleLevelEnum level;

    /**
     * 平台层角色编码。
     *
     * 只要拥有以下任意角色，就可以进入平台管理端。
     *
     * 注意：
     * TENANT_ADMIN、CRM_ADMIN 是历史角色，暂时也归入平台层，
     * 避免旧账号登录后无法判断平台类型。
     */
    private static final List<String> PLATFORM_LAYER_ROLE_CODES = Arrays.asList(
            SUPER_ADMIN.getCode(),
            TENANT_ADMIN.getCode(),
            CRM_ADMIN.getCode(),
            PLATFORM_ADMIN.getCode(),
            PLATFORM_STAFF.getCode()
    );

    /**
     * 门店层角色编码。
     *
     * 只要拥有以下任意角色，就可以进入门店管理端。
     */
    private static final List<String> STORE_LAYER_ROLE_CODES = Arrays.asList(
            STORE_ADMIN.getCode(),
            store_manager.getCode(),
            STORE_STAFF.getCode()
    );

    /**
     * 是否超级管理员。
     *
     * 保留原方法，避免影响其它地方调用。
     */
    public static boolean isSuperAdmin(String code) {
        return ObjectUtils.equalsAny(code, SUPER_ADMIN.getCode());
    }

    /**
     * 是否物业管理员。
     *
     * 原有角色判断，保留兼容。
     */
    public static boolean isTenantAdmin(String code) {
        return ObjectUtils.equalsAny(code, TENANT_ADMIN.getCode());
    }

    /**
     * 是否 CRM 管理员。
     *
     * 原有角色判断，保留兼容。
     */
    public static boolean isCrmAdmin(String code) {
        return ObjectUtils.equalsAny(code, CRM_ADMIN.getCode());
    }

    /**
     * 是否平台管理员。
     */
    public static boolean isPlatformAdmin(String code) {
        return ObjectUtils.equalsAny(code, PLATFORM_ADMIN.getCode());
    }

    /**
     * 是否平台员工。
     */
    public static boolean isPlatformStaff(String code) {
        return ObjectUtils.equalsAny(code, PLATFORM_STAFF.getCode());
    }

    /**
     * 是否门店管理员。
     */
    public static boolean isStoreAdmin(String code) {
        return ObjectUtils.equalsAny(code, STORE_ADMIN.getCode());
    }

    /**
     * 是否酒店管理员。
     */
    public static boolean isHotelManager(String code) {
        return ObjectUtils.equalsAny(code, store_manager.getCode());
    }

    /**
     * 是否门店员工。
     */
    public static boolean isStoreStaff(String code) {
        return ObjectUtils.equalsAny(code, STORE_STAFF.getCode());
    }

    /**
     * 是否平台层角色。
     *
     * 平台层包括：
     * 1. 超级管理员；
     * 2. 物业管理员；
     * 3. CRM 管理员；
     * 4. 平台管理员；
     * 5. 平台员工。
     */
    public static boolean isPlatformLayerRole(String code) {
        return code != null && PLATFORM_LAYER_ROLE_CODES.contains(code);
    }

    /**
     * 是否门店层角色。
     *
     * 门店层包括：
     * 1. 门店管理员；
     * 2. 酒店管理员 store_manager；
     * 3. 门店员工。
     */
    public static boolean isStoreLayerRole(String code) {
        return code != null && STORE_LAYER_ROLE_CODES.contains(code);
    }

    /**
     * 是否拥有超级管理员角色。
     */
    public static boolean hasSuperAdmin(Collection<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return false;
        }
        for (String roleCode : roleCodes) {
            if (isSuperAdmin(roleCode)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 是否拥有物业管理员角色。
     */
    public static boolean hasTenantAdmin(Collection<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return false;
        }
        for (String roleCode : roleCodes) {
            if (isTenantAdmin(roleCode)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 是否拥有 CRM 管理员角色。
     */
    public static boolean hasCrmAdmin(Collection<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return false;
        }
        for (String roleCode : roleCodes) {
            if (isCrmAdmin(roleCode)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 是否拥有平台管理员角色。
     */
    public static boolean hasPlatformAdmin(Collection<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return false;
        }
        for (String roleCode : roleCodes) {
            if (isPlatformAdmin(roleCode)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 是否拥有平台员工角色。
     */
    public static boolean hasPlatformStaff(Collection<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return false;
        }
        for (String roleCode : roleCodes) {
            if (isPlatformStaff(roleCode)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 是否拥有门店管理员角色。
     */
    public static boolean hasStoreAdmin(Collection<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return false;
        }
        for (String roleCode : roleCodes) {
            if (isStoreAdmin(roleCode)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 是否拥有酒店管理员角色。
     */
    public static boolean hasHotelManager(Collection<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return false;
        }
        for (String roleCode : roleCodes) {
            if (isHotelManager(roleCode)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 是否拥有门店员工角色。
     */
    public static boolean hasStoreStaff(Collection<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return false;
        }
        for (String roleCode : roleCodes) {
            if (isStoreStaff(roleCode)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 是否拥有平台层角色。
     *
     * 登录平台判断时优先判断这个方法。
     *
     * 只要用户拥有以下任意角色，就进入平台管理端：
     * 1. super_admin；
     * 2. tenant_admin；
     * 3. crm_admin；
     * 4. platform_admin；
     * 5. platform_staff。
     */
    public static boolean hasPlatformLayerRole(Collection<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return false;
        }
        for (String roleCode : roleCodes) {
            if (isPlatformLayerRole(roleCode)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 是否拥有门店层角色。
     *
     * 用户拥有以下任意角色，就进入门锁 / 门店系统：
     * 1. store_admin；
     * 2. store_manager；
     * 3. store_staff。
     */
    public static boolean hasStoreLayerRole(Collection<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return false;
        }
        for (String roleCode : roleCodes) {
            if (isStoreLayerRole(roleCode)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 根据角色编码获取角色枚举。
     */
    public static RoleCodeEnum getByCode(String code) {
        if (code == null) {
            return null;
        }
        for (RoleCodeEnum item : values()) {
            if (item.getCode().equals(code)) {
                return item;
            }
        }
        return null;
    }


    /**
     * 是否内部平台角色。
     *
     * 兼容旧代码方法名。
     *
     * 旧命名：
     * internalPlatformRole
     *
     * 新命名：
     * platformLayerRole
     */
    public static boolean isInternalPlatformRole(String code) {
        return isPlatformLayerRole(code);
    }

    /**
     * 是否客户端 / 门店端角色。
     *
     * 兼容旧代码方法名。
     *
     * 旧命名：
     * clientPlatformRole
     *
     * 新命名：
     * storeLayerRole
     */
    public static boolean isClientPlatformRole(String code) {
        return isStoreLayerRole(code);
    }

    /**
     * 是否拥有内部平台角色。
     *
     * 兼容旧代码方法名。
     *
     * 等价于：
     * hasPlatformLayerRole(roleCodes)
     */
    public static boolean hasInternalPlatformRole(Collection<String> roleCodes) {
        return hasPlatformLayerRole(roleCodes);
    }

    /**
     * 是否拥有客户端 / 门店端角色。
     *
     * 兼容旧代码方法名。
     *
     * 等价于：
     * hasStoreLayerRole(roleCodes)
     */
    public static boolean hasClientPlatformRole(Collection<String> roleCodes) {
        return hasStoreLayerRole(roleCodes);
    }


    /**
     * 根据角色编码获取角色名称。
     *
     * 如果找不到对应枚举，则直接返回原始 code，
     * 避免页面显示空值。
     */
    public static String getNameByCode(String code) {
        RoleCodeEnum roleCodeEnum = getByCode(code);
        return roleCodeEnum == null ? code : roleCodeEnum.getName();
    }

    /**
     * 根据角色编码获取角色层级。
     */
    public static RoleLayerEnum getLayerByCode(String code) {
        RoleCodeEnum roleCodeEnum = getByCode(code);
        return roleCodeEnum == null ? null : roleCodeEnum.getLayer();
    }

    /**
     * 根据角色编码获取角色级别。
     */
    public static RoleLevelEnum getLevelByCode(String code) {
        RoleCodeEnum roleCodeEnum = getByCode(code);
        return roleCodeEnum == null ? null : roleCodeEnum.getLevel();
    }

    /**
     * 角色所属层级。
     */
    @Getter
    @AllArgsConstructor
    public enum RoleLayerEnum {

        /**
         * 平台层。
         *
         * 例如：
         * 1. 超级管理员；
         * 2. 物业管理员；
         * 3. CRM 管理员；
         * 4. 平台管理员；
         * 5. 平台员工。
         */
        PLATFORM("PLATFORM", "平台层"),

        /**
         * 门店层。
         *
         * 例如：
         * 1. 门店管理员；
         * 2. 酒店管理员 store_manager；
         * 3. 门店员工。
         */
        STORE("STORE", "门店层");

        /**
         * 层级编码。
         */
        private final String code;

        /**
         * 层级名称。
         */
        private final String name;

    }

    /**
     * 角色级别。
     */
    @Getter
    @AllArgsConstructor
    public enum RoleLevelEnum {

        /**
         * 超级管理员。
         */
        SUPER_ADMIN("SUPER_ADMIN", "超级管理员"),

        /**
         * 管理员。
         */
        ADMIN("ADMIN", "管理员"),

        /**
         * 员工。
         */
        STAFF("STAFF", "员工");

        /**
         * 级别编码。
         */
        private final String code;

        /**
         * 级别名称。
         */
        private final String name;

    }

}