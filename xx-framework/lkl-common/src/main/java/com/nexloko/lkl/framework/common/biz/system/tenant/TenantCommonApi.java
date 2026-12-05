package com.nexloko.lkl.framework.common.biz.system.tenant;

import java.util.List;

/**
 * 多物业的 API 接口
 *
 * @author jack
 */
public interface TenantCommonApi {

    /**
     * 获得所有物业
     *
     * @return 物业编号数组
     */
    List<Long> getTenantIdList();

    /**
     * 校验物业是否合法
     *
     * @param id 物业编号
     */
    void validateTenant(Long id);

}
