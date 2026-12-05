package com.nexloko.lkl.module.openapi.service.openapilog;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.openapi.dal.mongo.dataobject.OpenApiLogDO;

import java.time.LocalDateTime;

public interface OpenApiLogService {

    OpenApiLogDO getLog(String id);

    PageResult<OpenApiLogDO> getLogPage(Long storeId, String appId, String interfacePath, Integer resultCode, LocalDateTime startTime, LocalDateTime endTime, Integer pageNo, Integer pageSize);

    void saveLog(OpenApiLogDO log);

}