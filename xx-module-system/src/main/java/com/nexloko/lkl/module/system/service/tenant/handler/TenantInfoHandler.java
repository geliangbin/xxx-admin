package com.nexloko.lkl.module.system.service.tenant.handler;

import com.nexloko.lkl.module.system.dal.dataobject.tenant.TenantDO;

/**
 * 物业信息处理
 * 目的：尽量减少物业逻辑耦合到系统中
 *
 * @author jack
 */
public interface TenantInfoHandler {

    /**
     * 基于传入的物业信息，进行相关逻辑的执行
     * 例如说，创建用户时，超过最大账户配额
     *
     * @param tenant 物业信息
     */
    void handle(TenantDO tenant);

}
