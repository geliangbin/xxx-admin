package com.nexloko.lkl.module.hotel.service.log;

import com.nexloko.lkl.framework.tenant.core.context.TenantContextHolder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Objects;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.SELF_IOT_STORE_FORBIDDEN;

/** 日志的物业约束跟随系统开关；门店授权和设备绑定约束始终由业务层核验。 */
@Service
public class LockLogTenantPolicy {

    @Value("${lkl.tenant.enable:true}")
    private boolean enabled = true;

    public boolean isEnabled() {
        return enabled;
    }

    public Long storageTenantId(Integer storeTenantId) {
        if (storeTenantId != null) {
            return storeTenantId.longValue();
        }
        if (!enabled) {
            // 单物业模式允许 h_store.tenant_id 未维护；0 只作为日志兼容标识。
            return 0L;
        }
        throw exception(SELF_IOT_STORE_FORBIDDEN);
    }

    public void checkCurrentTenant(Long targetTenantId) {
        if (enabled && (targetTenantId == null
                || !Objects.equals(targetTenantId, TenantContextHolder.getTenantId()))) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
    }

    public Long queryTenantId() {
        if (!enabled) {
            return null;
        }
        Long tenantId = TenantContextHolder.getTenantId();
        if (tenantId == null) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
        return tenantId;
    }
}
