package com.nexloko.lkl.module.system.api.tenant;

import com.nexloko.lkl.framework.common.biz.system.tenant.TenantCommonApi;
import com.nexloko.lkl.module.system.service.tenant.TenantService;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.List;

/**
 * 多物业的 API 实现类
 *
 * @author jack
 */
@Service
public class TenantApiImpl implements TenantCommonApi {

    @Resource
    private TenantService tenantService;

    @Override
    public List<Long> getTenantIdList() {
        return tenantService.getTenantIdList();
    }

    @Override
    public void validateTenant(Long id) {
        tenantService.validTenant(id);
    }

}
