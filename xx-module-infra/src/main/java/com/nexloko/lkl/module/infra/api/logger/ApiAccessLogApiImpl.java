package com.nexloko.lkl.module.infra.api.logger;

import com.nexloko.lkl.framework.common.biz.infra.logger.ApiAccessLogCommonApi;
import com.nexloko.lkl.framework.common.biz.infra.logger.dto.ApiAccessLogCreateReqDTO;
import com.nexloko.lkl.module.infra.service.logger.ApiAccessLogService;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;

/**
 * API 访问日志的 API 实现类
 *
 * @author jack
 */
@Service
@Validated
public class ApiAccessLogApiImpl implements ApiAccessLogCommonApi {

    @Resource
    private ApiAccessLogService apiAccessLogService;

    @Override
    public void createApiAccessLog(ApiAccessLogCreateReqDTO createDTO) {
        apiAccessLogService.createApiAccessLog(createDTO);
    }

}
