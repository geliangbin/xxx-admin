package com.nexloko.lkl.framework.tenant.core.service;

import java.util.List;

/**
 * Tenant 框架 Service 接口，定义获取物业信息
 *
 * @author jack
 */
public interface TenantFrameworkService {

    /**
     * 获得所有物业
     *
     * @return 物业编号数组
     */
    List<Long> getTenantIds();

    /**
     * 校验物业是否合法
     *
     * @param id 物业编号
     */
    void validTenant(Long id);

}
