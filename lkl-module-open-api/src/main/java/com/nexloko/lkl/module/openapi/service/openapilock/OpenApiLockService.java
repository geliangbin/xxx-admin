package com.nexloko.lkl.module.openapi.service.openapilock;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.openapi.controller.open.lock.vo.*;

public interface OpenApiLockService {

    CommonResult<Object> syncTime(SyncTimeReqVO reqVO);

    CommonResult<Object> activate(ActivateReqVO reqVO);

    CommonResult<Object> openLock(OpenLockReqVO reqVO);

    CommonResult<Object> factoryReset(FactoryResetReqVO reqVO);

    CommonResult<Object> getPassword(String macValue, Long storeId);

    CommonResult<Object> notifyResult(Object reqVO);

}