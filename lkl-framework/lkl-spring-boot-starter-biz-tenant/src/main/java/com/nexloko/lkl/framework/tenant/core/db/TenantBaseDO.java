package com.nexloko.lkl.framework.tenant.core.db;

import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 拓展多物业的 BaseDO 基类
 *
 * @author jack
 */
@Data
@EqualsAndHashCode(callSuper = true)
public abstract class TenantBaseDO extends BaseDO {

    /**
     * 多物业编号
     */
    private Long tenantId;

}
