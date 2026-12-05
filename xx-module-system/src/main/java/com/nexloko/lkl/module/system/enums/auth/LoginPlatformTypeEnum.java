package com.nexloko.lkl.module.system.enums.auth;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 登录平台类型枚举。
 *
 * <p>
 * 根据登录账号拥有的角色，判断用户登录后应该进入哪个平台。
 * </p>
 *
 * <pre>
 * 一、平台层角色：
 * 1. 超级管理员 super_admin
 * 2. 物业管理员 tenant_admin
 * 3. CRM 管理员 crm_admin
 * 4. 平台管理员 platform_admin
 * 5. 平台员工 platform_staff
 *
 * 二、门锁 / 门店系统角色：
 * 1. 门店管理员 store_admin
 * 2. 酒店管理员 store_manager
 * 3. 门店员工 store_staff
 * </pre>
 *
 * <p>
 * 登录后跳转规则：
 * </p>
 *
 * <pre>
 * 平台端 / 门店端不再对应单独首页页面。
 * 登录后由前端根据动态菜单进入第一个可访问业务页面。
 * </pre>
 */
@Getter
@AllArgsConstructor
public enum LoginPlatformTypeEnum {

    /**
     * 平台管理端。
     *
     * 适用角色：
     * 1. 超级管理员；
     * 2. 物业管理员；
     * 3. CRM 管理员；
     * 4. 平台管理员；
     * 5. 平台员工。
     *
     * 登录后进入：
     * 前端根据动态菜单自动进入第一个可访问业务页面
     */
    PLATFORM(
            "PLATFORM",
            "平台管理端",
            "公司内部平台",
            "/",
            true,
            false
    ),

    /**
     * 门锁 / 门店系统。
     *
     * 适用角色：
     * 1. 门店管理员；
     * 2. 酒店管理员 store_manager；
     * 3. 门店员工。
     *
     * 登录后进入：
     * 前端根据动态菜单自动进入第一个可访问业务页面
     */
    STORE(
            "STORE",
            "门店管理端",
            "具体门店管理端",
            "/",
            false,
            true
    );

    /**
     * 平台类型。
     *
     * 可选值：
     * PLATFORM：平台管理端
     * STORE：门店管理端
     *
     * 注意：
     * 这里字段名使用 type，是为了兼容原来 LoginPlatformServiceImpl 里面的 getType()。
     */
    private final String type;

    /**
     * 左上角显示名称。
     *
     * 例如：
     * 平台管理端
     * 门店管理端
     */
    private final String name;

    /**
     * 平台描述。
     *
     * 例如：
     * 公司内部平台
     * 具体门店管理端
     */
    private final String label;

    /**
     * 登录成功后的兼容入口。
     *
     * 平台端 / 门店端不再使用独立首页页面，统一返回 /，
     * 前端路由守卫会根据动态菜单自动进入第一个可访问业务页面。
     */
    private final String homePath;

    /**
     * 是否公司内部平台。
     *
     * true：平台管理端
     * false：不是平台管理端
     *
     * 注意：
     * 这里字段名使用 internalPlatform，是为了兼容原来 DTO 里面的 internalPlatform。
     */
    private final Boolean internalPlatform;

    /**
     * 是否客户端 / 门店端。
     *
     * true：门店管理端
     * false：不是门店管理端
     *
     * 注意：
     * 这里字段名使用 clientPlatform，是为了兼容原来 DTO 里面的 clientPlatform。
     */
    private final Boolean clientPlatform;

    /**
     * 兼容新命名：code。
     *
     * 如果其它地方使用 getCode()，也可以正常编译。
     */
    public String getCode() {
        return this.type;
    }

    /**
     * 兼容新命名：platformLayer。
     *
     * 如果其它地方使用 getPlatformLayer()，也可以正常编译。
     */
    public Boolean getPlatformLayer() {
        return this.internalPlatform;
    }

    /**
     * 兼容新命名：storeLayer。
     *
     * 如果其它地方使用 getStoreLayer()，也可以正常编译。
     */
    public Boolean getStoreLayer() {
        return this.clientPlatform;
    }

}