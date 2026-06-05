package com.nexloko.lkl.framework.security.core;

import cn.hutool.core.map.MapUtil;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.nexloko.lkl.framework.common.enums.UserTypeEnum;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 登录用户信息
 *
 * @author jack
 */
@Data
public class LoginUser {

    /**
     * 用户昵称，对应 system_users.nickname
     */
    public static final String INFO_KEY_NICKNAME = "nickname";

    /**
     * 部门编号，对应 system_users.dept_id
     */
    public static final String INFO_KEY_DEPT_ID = "deptId";

    /**
     * 真实用户名 / 登录账号，对应 system_users.username
     */
    public static final String INFO_KEY_USERNAME = "username";

    /**
     * 用户编号
     */
    private Long id;

    /**
     * 真实用户名 / 登录账号
     *
     * 对应 system_users.username
     */
    private String username;

    /**
     * 用户类型
     *
     * 关联 {@link UserTypeEnum}
     */
    private Integer userType;

    /**
     * 额外的用户信息
     */
    private Map<String, String> info;

    /**
     * 物业编号
     */
    private Long tenantId;

    /**
     * 授权范围
     */
    private List<String> scopes;

    /**
     * 过期时间
     */
    private LocalDateTime expiresTime;

    // ========== 上下文 ==========

    /**
     * 上下文字段，不进行持久化
     *
     * 1. 用于基于 LoginUser 维度的临时缓存
     */
    @JsonIgnore
    private Map<String, Object> context;

    /**
     * 访问的物业编号
     */
    private Long visitTenantId;

    public void setContext(String key, Object value) {
        if (context == null) {
            context = new HashMap<>();
        }
        context.put(key, value);
    }

    public <T> T getContext(String key, Class<T> type) {
        return MapUtil.get(context, key, type);
    }

}
