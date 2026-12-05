package com.nexloko.lkl.module.openapi.framework.aop;

import com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil;
import com.nexloko.lkl.module.openapi.dal.dataobject.openapiapp.OpenApiAppDO;
import com.nexloko.lkl.module.openapi.enums.ErrorCodeConstants;
import com.nexloko.lkl.module.openapi.service.openapiapp.OpenApiAppService;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;

@Aspect
@Component
public class OpenApiAppStoreValidatorAspect {

    private static final Logger log = LoggerFactory.getLogger(OpenApiAppStoreValidatorAspect.class);

    @Resource
    private OpenApiAppService openApiAppService;

    /**
     * 拦截所有 open-api 下的 open 包及其子包接口方法
     */
    @Before("execution(* com.nexloko.lkl.module.openapi.controller.open..*.*(..))")
    public void autoInjectStoreId(JoinPoint joinPoint) {
        // 获取请求
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return;
        }

        HttpServletRequest request = attributes.getRequest();
        String appId = request.getHeader("appId");

        // 根据 appId 获取 storeId
        Long storeId = getStoreIdByAppId(appId);
        if (storeId == null) {
            return;
        }

        // 将 storeId 注入到请求参数中
        injectStoreId(joinPoint, storeId);
    }

    /**
     * 根据 appId 获取 storeId
     *
     * @param appId 应用ID
     * @return storeId 或 null
     */
    private Long getStoreIdByAppId(String appId) {
        OpenApiAppDO app = openApiAppService.getAppByAppId(appId);
        if (app == null) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_APP_NOT_EXISTS);
        }
        return app.getStoreId();
    }

    /**
     * 将 storeId 注入到方法参数中
     *
     * @param joinPoint 切点
     * @param storeId 门店ID
     */
    private void injectStoreId(JoinPoint joinPoint, Long storeId) {
        Object[] args = joinPoint.getArgs();
        for (Object arg : args) {
            if (arg == null) {
                continue;
            }

            // 尝试调用 setStoreId 方法
            try {
                Method method = arg.getClass().getMethod("setStoreId", Long.class);
                method.invoke(arg, storeId);
                log.debug("已自动注入 storeId={} 到参数: {}", storeId, arg.getClass().getSimpleName());
                return;
            } catch (NoSuchMethodException e) {
                // 该参数没有 setStoreId 方法，继续尝试下一个
            } catch (Exception e) {
                log.debug("注入 storeId 失败: {}", e.getMessage());
            }
        }
    }
}