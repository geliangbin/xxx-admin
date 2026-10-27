package com.nexloko.lkl.framework.common.biz.system.logger;

import javax.servlet.http.HttpServletRequest;

/**
 * Optional bridge: keep the shared logging framework independent of the hotel module.
 * A store is included in a log only after the hotel authorization service has verified it.
 * NOTE: A verified request context is not a substitute for the business entity's persisted store.
 */
public interface OperateLogStoreScope {
    Long resolveAuthorizedStoreId(HttpServletRequest request, Object[] args);
    boolean hasStorePermission(Long storeId);
}
