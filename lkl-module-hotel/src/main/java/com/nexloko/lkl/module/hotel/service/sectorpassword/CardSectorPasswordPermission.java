package com.nexloko.lkl.module.hotel.service.sectorpassword;

import com.nexloko.lkl.framework.common.biz.system.permission.PermissionCommonApi;
import com.nexloko.lkl.framework.security.core.LoginUser;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.framework.tenant.core.util.TenantUtils;
import org.springframework.stereotype.Component;

@Component
public class CardSectorPasswordPermission {

    private static final String UNIFIED_PASSWORD = "hotel:write-card:unified-sector-password";

    private final PermissionCommonApi permissionApi;

    public CardSectorPasswordPermission(PermissionCommonApi permissionApi) {
        this.permissionApi = permissionApi;
    }

    public boolean canManageUnifiedPassword() {
        return hasPermission(UNIFIED_PASSWORD);
    }

    boolean hasPermission(String permission) {
        LoginUser user = SecurityFrameworkUtils.getLoginUser();
        if (user == null || user.getId() == null) {
            return false;
        }
        // 跨物业访问时，按钮授权仍取自登录账号所属物业。后续门店检查使用目标物业。
        if (SecurityFrameworkUtils.skipPermissionCheck()) {
            return user.getTenantId() != null && TenantUtils.execute(user.getTenantId(),
                    () -> permissionApi.hasAnyPermissions(user.getId(), permission));
        }
        return permissionApi.hasAnyPermissions(user.getId(), permission);
    }
}
