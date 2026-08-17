package com.nexloko.lkl.module.openapi.framework.signature.aop;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil;
import com.nexloko.lkl.framework.common.util.servlet.ServletUtils;
import com.nexloko.lkl.module.openapi.dal.dataobject.openapiapp.OpenApiAppDO;
import com.nexloko.lkl.module.openapi.dal.mongo.dataobject.OpenApiLogDO;
import com.nexloko.lkl.module.openapi.enums.ErrorCodeConstants;
import com.nexloko.lkl.module.openapi.framework.permission.annotation.ApiLevel;
import com.nexloko.lkl.module.openapi.framework.security.OpenApiIpWhitelistValidator;
import com.nexloko.lkl.module.openapi.framework.security.OpenApiRateLimiter;
import com.nexloko.lkl.module.openapi.framework.signature.annotation.OpenApiSignature;
import com.nexloko.lkl.module.openapi.framework.signature.core.OpenApiSignatureValidator;
import com.nexloko.lkl.module.openapi.service.openapiapp.OpenApiAppService;
import com.nexloko.lkl.module.openapi.service.openapilog.OpenApiLogService;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;

/**
 * 第三方API签名验证切面（独立实现，不影响现有ApiSignatureAspect）
 *
 * @author 耐克斯
 */
@Aspect
@Component
public class OpenApiSignatureAspect {

    private static final Logger log = LoggerFactory.getLogger(OpenApiSignatureAspect.class);

    @Resource
    private OpenApiSignatureValidator signatureValidator;

    @Resource
    private OpenApiAppService openApiAppService;

    @Resource
    private OpenApiIpWhitelistValidator ipWhitelistValidator;

    @Resource
    private OpenApiRateLimiter rateLimiter;

    @Resource
    private OpenApiLogService openApiLogService;

    @Around("@annotation(openApiSignature)")
    public Object around(ProceedingJoinPoint joinPoint, OpenApiSignature openApiSignature) throws Throwable {
        // 1. 检查是否启用签名验证
        if (!openApiSignature.enabled()) {
            return joinPoint.proceed();
        }

        // 2. 从 Header 获取签名参数
        HttpServletRequest request = ServletUtils.getRequest();
        String appId = request.getHeader("appId");
        String timestamp = request.getHeader("timestamp");
        String nonce = request.getHeader("nonce");
        String sign = request.getHeader("sign");
        String interfacePath = request.getRequestURI();
        String requestMethod = request.getMethod();
        String clientIp = ServletUtils.getClientIP();

        // 3. 验证必填参数
        validateParams(appId, timestamp, nonce, sign);

        // 4. 验证应用是否有效
        openApiAppService.validateApp(appId);

        // 5. 获取应用信息
        OpenApiAppDO app = openApiAppService.getAppByAppId(appId);

        // 6. 验证 IP 白名单
        ipWhitelistValidator.validate(app, clientIp);

        // 7. 验证时间戳（防重放攻击）
        signatureValidator.validateTimestamp(timestamp, openApiSignature.timeout());

        // 8. 验证 nonce（防重放攻击）
        signatureValidator.validateNonce(appId, nonce, 900);

        // 9. 限流检查
        rateLimiter.checkRateLimit(appId, app.getRateLimit());

        // 10. 验证签名（HMAC-SHA256）
        signatureValidator.validate(request, app.getAppSecret(), sign);

        // 11. 权限级别检查
        checkApiLevel(joinPoint, app.getApiScope());

        // 12. 执行业务方法并记录日志
        return executeWithLog(joinPoint, app, interfacePath, requestMethod, clientIp);
    }

    /**
     * 执行业务方法并记录调用日志
     */
    private Object executeWithLog(ProceedingJoinPoint joinPoint, OpenApiAppDO app,
                                  String interfacePath, String requestMethod, String clientIp) throws Throwable {
        long startTime = System.currentTimeMillis();
        OpenApiLogDO logDO = new OpenApiLogDO();
        logDO.setStoreId(app.getStoreId());
        logDO.setAppId(app.getAppId());
        logDO.setAppName(app.getAppName());
        logDO.setInterfacePath(interfacePath);
        logDO.setRequestMethod(requestMethod);
        logDO.setClientIp(clientIp);

        try {
            // 获取请求参数
            Object[] args = joinPoint.getArgs();
            if (args != null && args.length > 0) {
                Object firstArg = args[0];
                if (firstArg != null) {
                    logDO.setRequestParams(firstArg.toString());
                }
            }

            // 执行业务方法
            Object result = joinPoint.proceed();

            // 记录成功日志
            long executeTime = System.currentTimeMillis() - startTime;
            logDO.setExecuteTime((int) executeTime);
            logDO.setResultCode(0);
            logDO.setResultMessage("成功");
            logDO.setResponseResult(result != null ? result.toString() : null);

            return result;
        } catch (Exception e) {
            // 记录异常日志
            long executeTime = System.currentTimeMillis() - startTime;
            logDO.setExecuteTime((int) executeTime);
            logDO.setResultCode(-1);
            logDO.setResultMessage(e.getMessage());

            // 异步保存日志，不影响主流程
            try {
                openApiLogService.saveLog(logDO);
            } catch (Exception ex) {
                log.error("[OpenAPI调用日志] 保存失败", ex);
            }

            throw e;
        } finally {
            // 成功时也保存日志
            if (logDO.getResultCode() != null && logDO.getResultCode() == 0) {
                try {
                    openApiLogService.saveLog(logDO);
                } catch (Exception e) {
                    log.error("[OpenAPI调用日志] 保存失败", e);
                }
            }
        }
    }

    /**
     * 验证签名参数是否完整
     *
     * @param appId     应用ID
     * @param timestamp 时间戳
     * @param nonce     随机字符串
     * @param sign      签名值
     */
    private void validateParams(String appId, String timestamp, String nonce, String sign) {
        if (StrUtil.isBlank(appId)) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_SIGNATURE_APP_ID_MISSING);
        }
        if (StrUtil.isBlank(timestamp)) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_SIGNATURE_TIMESTAMP_MISSING);
        }
        if (StrUtil.isBlank(nonce)) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_SIGNATURE_NONCE_MISSING);
        }
        if (StrUtil.isBlank(sign)) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_SIGNATURE_SIGN_MISSING);
        }
    }

    /**
     * 检查API权限级别
     *
     * @param joinPoint 切点
     * @param appApiScope 应用权限范围
     */
    private void checkApiLevel(ProceedingJoinPoint joinPoint, String appApiScope) {
        try {
            Method method = getMethod(joinPoint);
            ApiLevel apiLevel = method.getAnnotation(ApiLevel.class);
            
            if (apiLevel == null) {
                return;
            }

            String requiredLevel = apiLevel.value();
            int appLevel = parseApiLevel(appApiScope);
            int requiredLevelValue = parseApiLevel(requiredLevel);

            if (appLevel < requiredLevelValue) {
                throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_PERMISSION_DENIED);
            }
        } catch (NoSuchMethodException e) {
            // 忽略
        }
    }

    /**
     * 获取方法对象
     */
    private Method getMethod(ProceedingJoinPoint joinPoint) throws NoSuchMethodException {
        String methodName = joinPoint.getSignature().getName();
        Class<?> targetClass = joinPoint.getTarget().getClass();
        Method[] methods = targetClass.getMethods();
        
        for (Method method : methods) {
            if (method.getName().equals(methodName)) {
                return method;
            }
        }
        throw new NoSuchMethodException(methodName);
    }

    /**
     * 解析API权限级别
     *
     * @param level 权限级别字符串
     * @return 权限级别数值
     */
    private int parseApiLevel(String level) {
        switch (level) {
            case "basic":
                return 1;
            case "premium":
                return 2;
            case "all":
                return 3;
            default:
                return 0;
        }
    }

}