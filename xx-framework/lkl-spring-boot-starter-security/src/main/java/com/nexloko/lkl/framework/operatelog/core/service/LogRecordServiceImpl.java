package com.nexloko.lkl.framework.operatelog.core.service;

import com.nexloko.lkl.framework.common.biz.system.logger.OperateLogCommonApi;
import com.nexloko.lkl.framework.common.biz.system.logger.OperateLogStoreScope;
import com.nexloko.lkl.framework.common.biz.system.logger.OperateLogOperationClassifier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.ObjectProvider;
import java.util.UUID;
import com.nexloko.lkl.framework.common.biz.system.logger.dto.OperateLogCreateReqDTO;
import com.nexloko.lkl.framework.common.util.monitor.TracerUtils;
import com.nexloko.lkl.framework.common.util.servlet.ServletUtils;
import com.nexloko.lkl.framework.security.core.LoginUser;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.mzt.logapi.beans.LogRecord;
import com.mzt.logapi.service.ILogRecordService;
import lombok.extern.slf4j.Slf4j;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * 操作日志 ILogRecordService 实现类
 *
 * 基于 {@link OperateLogCommonApi} 实现，记录操作日志
 *
 * @author
 */
@Slf4j
public class LogRecordServiceImpl implements ILogRecordService {

    /**
     * 当前请求已经通过 @LogRecord 写入精细化操作日志。
     * Controller 兜底切面根据该标记避免重复记录。
     */
    public static final String LOG_RECORD_CREATED_ATTRIBUTE = LogRecordServiceImpl.class.getName() + ".CREATED";

    @Resource
    private OperateLogCommonApi operateLogApi;

    @Autowired
    private ObjectProvider<OperateLogStoreScope> storeScopeProvider;

    @Override
    public void record(LogRecord logRecord) {
        OperateLogCreateReqDTO reqDTO = new OperateLogCreateReqDTO();
        try {
            reqDTO.setTraceId(TracerUtils.getTraceId());
            reqDTO.setOperationId(UUID.randomUUID().toString());
            reqDTO.setOperationResult("RECORDED"); // @LogRecord does not always imply business success
            // 补充用户信息
            fillUserFields(reqDTO);
            // 补全模块信息
            fillModuleFields(reqDTO, logRecord);
            // 补全请求信息
            fillRequestFields(reqDTO);
            reqDTO.setOperationType(OperateLogOperationClassifier.classify(
                    reqDTO.getRequestMethod(), reqDTO.getRequestUrl(), reqDTO.getSubType()));
            HttpServletRequest currentRequest = ServletUtils.getRequest();
            boolean isStoreBusiness = currentRequest != null && currentRequest.getRequestURI() != null
                    && (currentRequest.getRequestURI().contains("/hotel/") || currentRequest.getRequestURI().contains("/iot/"));
            OperateLogStoreScope storeScope = storeScopeProvider.getIfAvailable();
            Long verifiedStoreId = storeScope == null ? null : storeScope.resolveAuthorizedStoreId(currentRequest, null);
            reqDTO.setStoreId(verifiedStoreId);
            reqDTO.setScopeType(isStoreBusiness ? (verifiedStoreId == null ? "UNRESOLVED" : "STORE") : "GLOBAL");

            // 2. 异步记录日志
            operateLogApi.createOperateLogAsync(reqDTO);
            markRequestLogRecordCreated();
        } catch (Throwable ex) {
            // 由于 @Async 异步调用，这里打印下日志，更容易跟进
            log.error("[record][url({}) log({}) 发生异常]", reqDTO.getRequestUrl(), reqDTO, ex);
        }
    }

    private static void markRequestLogRecordCreated() {
        HttpServletRequest request = ServletUtils.getRequest();
        if (request != null) {
            request.setAttribute(LOG_RECORD_CREATED_ATTRIBUTE, Boolean.TRUE);
        }
    }

    private static void fillUserFields(OperateLogCreateReqDTO reqDTO) {
        // 使用 SecurityFrameworkUtils。因为要考虑，rpc、mq、job，它其实不是 web；
        LoginUser loginUser = SecurityFrameworkUtils.getLoginUser();
        if (loginUser == null) {
            return;
        }
        reqDTO.setUserId(loginUser.getId());
        reqDTO.setUserType(loginUser.getUserType());
        reqDTO.setTenantId(loginUser.getVisitTenantId() != null ? loginUser.getVisitTenantId() : loginUser.getTenantId());
    }

    public static void fillModuleFields(OperateLogCreateReqDTO reqDTO, LogRecord logRecord) {
        reqDTO.setType(logRecord.getType()); // 大模块类型，例如：CRM 客户
        reqDTO.setSubType(logRecord.getSubType());// 操作名称，例如：转移客户
        reqDTO.setBizId(Long.parseLong(logRecord.getBizNo())); // 业务编号，例如：客户编号
        reqDTO.setAction(logRecord.getAction());// 操作内容，例如：修改编号为 1 的用户信息，将性别从男改成女，将姓名从耐客斯改成源码。
        reqDTO.setExtra(logRecord.getExtra()); // 拓展字段，有些复杂的业务，需要记录一些字段 ( JSON 格式 )，例如说，记录订单编号，{ orderId: "1"}
    }

    private static void fillRequestFields(OperateLogCreateReqDTO reqDTO) {
        // 获得 Request 对象
        HttpServletRequest request = ServletUtils.getRequest();
        if (request == null) {
            return;
        }
        // 补全请求信息
        reqDTO.setRequestMethod(request.getMethod());
        reqDTO.setRequestUrl(request.getRequestURI());
        reqDTO.setUserIp(ServletUtils.getClientIP(request));
        reqDTO.setUserAgent(ServletUtils.getUserAgent(request));
    }

    @Override
    public List<LogRecord> queryLog(String bizNo, String type) {
        throw new UnsupportedOperationException("使用 OperateLogApi 进行操作日志的查询");
    }

    @Override
    public List<LogRecord> queryLogByBizNo(String bizNo, String type, String subType) {
        throw new UnsupportedOperationException("使用 OperateLogApi 进行操作日志的查询");
    }

}