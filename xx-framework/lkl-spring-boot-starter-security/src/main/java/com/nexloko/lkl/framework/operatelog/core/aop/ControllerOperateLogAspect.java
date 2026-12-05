package com.nexloko.lkl.framework.operatelog.core.aop;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.biz.system.logger.OperateLogCommonApi;
import com.nexloko.lkl.framework.common.biz.system.logger.OperateLogStoreScope;
import com.nexloko.lkl.framework.common.biz.system.logger.OperateLogOperationClassifier;
import com.nexloko.lkl.framework.common.biz.system.logger.OperateLogRequestContext;
import org.springframework.beans.factory.ObjectProvider;
import com.nexloko.lkl.framework.common.biz.system.logger.dto.OperateLogCreateReqDTO;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.common.util.monitor.TracerUtils;
import com.nexloko.lkl.framework.common.util.servlet.ServletUtils;
import com.nexloko.lkl.framework.operatelog.core.service.LogRecordServiceImpl;
import com.nexloko.lkl.framework.security.core.LoginUser;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.temporal.TemporalAccessor;
import java.util.*;

/**
 * Controller 兜底操作日志切面。
 *
 * <p>说明：</p>
 * <ul>
 *     <li>已有 {@code @LogRecord} 的业务方法继续使用精细化日志，不重复记录；</li>
 *     <li>没有 {@code @LogRecord} 的写请求，仅对可识别的业务操作建立兜底日志；查询、轮询和无法识别的 POST 不盲目录入；</li>
 *     <li>主要解决新模块、新接口忘记手动补日志的问题。</li>
 * </ul>
 *
 */
@Aspect
@Slf4j
public class ControllerOperateLogAspect {

    /** 默认业务编号：部分查询/导出/批量操作没有单一业务 ID，用 0 兜底，避免日志落库失败。 */
    private static final Long DEFAULT_BIZ_ID = 0L;

    /** 日志内容最大长度，避免因为请求参数过大导致字段超长。 */
    private static final int ACTION_MAX_LENGTH = 1800;

    /** 扩展字段最大长度，避免因为请求参数过大导致字段超长。 */
    private static final int EXTRA_MAX_LENGTH = 3000;

    private static final List<String> BIZ_ID_FIELD_CANDIDATES = Arrays.asList(
            "id", "ids", "bizId", "orderId", "liveOrderId", "roomId", "deviceId", "deviceModelId",
            "writeCardId", "cardRecordId", "floorId", "buildId", "brandId", "userId", "roleId",
            "menuId", "deptId", "postId", "configId", "jobId", "templateId", "clientId"
    );

    private static final Set<String> SENSITIVE_FIELD_NAMES = new HashSet<>(Arrays.asList(
            "password", "oldPassword", "newPassword", "confirmPassword", "secret", "clientSecret", "accessToken",
            "refreshToken", "token", "appSecret", "privateKey", "authorization"
    ));

    /**
     * 不需要写入操作日志的后台接口。
     *
     * <p>说明：送物聊天记录属于高频聊天/轮询类接口，继续写 system_operate_log 会产生大量噪音，
     * 因此 HOTEL 送物聊天记录统一排除。</p>
     */
    private static final List<String> SKIP_OPERATE_LOG_URI_KEYWORDS = Arrays.asList(
            "/hotel/chat-record"
    );

    private final OperateLogCommonApi operateLogApi;
    private final ObjectProvider<OperateLogStoreScope> storeScopeProvider;

    public ControllerOperateLogAspect(OperateLogCommonApi operateLogApi,
                                      ObjectProvider<OperateLogStoreScope> storeScopeProvider) {
        this.operateLogApi = operateLogApi;
        this.storeScopeProvider = storeScopeProvider;
    }

    @Around("execution(public * com.nexloko.lkl.module..controller.admin..*Controller.*(..))")
    public Object recordAdminControllerOperateLog(ProceedingJoinPoint joinPoint) throws Throwable {
        Object result = joinPoint.proceed();
        recordIfNecessary(joinPoint, result);
        return result;
    }

    private void recordIfNecessary(ProceedingJoinPoint joinPoint, Object result) {
        try {
            HttpServletRequest request = ServletUtils.getRequest();
            if (request == null || shouldSkipRequest(request)) {
                return;
            }
            // Service 层已有 @LogRecord 时，不重复记录 Controller 兜底日志。
            if (Boolean.TRUE.equals(request.getAttribute(LogRecordServiceImpl.LOG_RECORD_CREATED_ATTRIBUTE))) {
                return;
            }
            LoginUser loginUser = SecurityFrameworkUtils.getLoginUser();
            if (loginUser == null || loginUser.getId() == null || loginUser.getUserType() == null) {
                return;
            }
            if (result instanceof CommonResult && !((CommonResult<?>) result).isSuccess()) {
                return;
            }

            Method method = getTargetMethod(joinPoint);
            Class<?> targetClass = AopUtils.getTargetClass(joinPoint.getTarget());
            String type = buildType(targetClass);
            String subType = buildSubType(method, request);
            String operationType = OperateLogOperationClassifier.classify(request.getMethod(), request.getRequestURI(), subType);
            // The broad Controller fallback MUST NOT turn query/polling endpoints into business operations.
            if ("QUERY".equals(operationType) || "OTHER".equals(operationType)) {
                return;
            }
            Long bizId = buildBizId(request, joinPoint.getArgs(), result);

            OperateLogCreateReqDTO reqDTO = new OperateLogCreateReqDTO();
            reqDTO.setTraceId(TracerUtils.getTraceId());
            reqDTO.setOperationId(UUID.randomUUID().toString());
            reqDTO.setOperationType(operationType);
            reqDTO.setOperationResult(Objects.toString(OperateLogRequestContext.result(request), "SUCCESS"));
            reqDTO.setTenantId(loginUser.getVisitTenantId() != null ? loginUser.getVisitTenantId() : loginUser.getTenantId());
            // Cross-store user authorization is a platform operation. It must never be silently
            // attributed to whichever store happens to be selected in the UI.
            boolean platformAudit = request.getRequestURI() != null
                    && request.getRequestURI().endsWith("/hotel/user-store/assign");
            boolean storeBusiness = isStoreBusinessRequest(request) && !platformAudit;
            OperateLogStoreScope storeScope = storeScopeProvider.getIfAvailable();
            Long verifiedStoreId = !storeBusiness || storeScope == null ? null
                    : storeScope.resolveAuthorizedStoreId(request, joinPoint.getArgs());
            reqDTO.setStoreId(verifiedStoreId);
            reqDTO.setScopeType(storeBusiness ? (verifiedStoreId == null ? "UNRESOLVED" : "STORE") : "GLOBAL");
            reqDTO.setUserId(loginUser.getId());
            reqDTO.setUserType(loginUser.getUserType());
            reqDTO.setType(type);
            reqDTO.setSubType(subType);
            reqDTO.setBizId(bizId);
            reqDTO.setAction(StrUtil.isNotBlank(OperateLogRequestContext.action(request))
                    ? limit(OperateLogRequestContext.action(request), ACTION_MAX_LENGTH)
                    : buildAction(subType, request, bizId));
            reqDTO.setExtra(buildExtra(joinPoint, method, targetClass, request));
            reqDTO.setRequestMethod(defaultIfBlank(request.getMethod(), "UNKNOWN"));
            reqDTO.setRequestUrl(defaultIfBlank(request.getRequestURI(), "UNKNOWN"));
            reqDTO.setUserIp(defaultIfBlank(ServletUtils.getClientIP(request), "UNKNOWN"));
            reqDTO.setUserAgent(defaultIfBlank(ServletUtils.getUserAgent(request), "UNKNOWN"));

            log.info("[operate-audit][submit] operationId={} method={} uri={} type={} scope={} storeId={} userId={} result={}",
                    reqDTO.getOperationId(), reqDTO.getRequestMethod(), reqDTO.getRequestUrl(),
                    reqDTO.getOperationType(), reqDTO.getScopeType(), reqDTO.getStoreId(),
                    reqDTO.getUserId(), reqDTO.getOperationResult());
            operateLogApi.createOperateLogAsync(reqDTO);
        } catch (Throwable ex) {
            // 操作日志不能影响主业务。
            log.error("[recordIfNecessary][Controller 兜底操作日志记录失败]", ex);
        }
    }

    private boolean shouldSkipRequest(HttpServletRequest request) {
        // Explicit @LogRecord audit is handled in LogRecordServiceImpl, not here.
        // Ordinary GET/HEAD/OPTIONS are excluded. Explicit GET exports are auditable.
        String method = request.getMethod().toUpperCase(Locale.ROOT);
        boolean explicitExport = "GET".equals(method) && request.getRequestURI() != null
                && StrUtil.containsIgnoreCase(request.getRequestURI(), "/export");
        if (!Arrays.asList("POST", "PUT", "PATCH", "DELETE").contains(method) && !explicitExport) {
            return true;
        }
        String uri = request.getRequestURI();

        // HOTEL 送物聊天记录：聊天/轮询类接口不写入操作日志，避免 system_operate_log 被大量无效记录污染。
        for (String skipUriKeyword : SKIP_OPERATE_LOG_URI_KEYWORDS) {
            if (StrUtil.containsIgnoreCase(uri, skipUriKeyword)) {
                return true;
            }
        }

        // 操作日志、访问日志、错误日志、登录日志本身属于审计查询，避免查询日志时继续写日志导致噪音。
        return StrUtil.containsIgnoreCase(uri, "/system/operate-log")
                || StrUtil.containsIgnoreCase(uri, "/infra/api-access-log")
                || StrUtil.containsIgnoreCase(uri, "/infra/api-error-log")
                || StrUtil.containsIgnoreCase(uri, "/system/login-log");
    }

    private Method getTargetMethod(ProceedingJoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        try {
            return joinPoint.getTarget().getClass().getMethod(method.getName(), method.getParameterTypes());
        } catch (NoSuchMethodException ignored) {
            return method;
        }
    }

    private String buildType(Class<?> targetClass) {
        Tag tag = AnnotationUtils.findAnnotation(targetClass, Tag.class);
        String tagName = tag != null && tag.name().length() > 0 ? tag.name() : targetClass.getSimpleName();
        tagName = tagName.replace("管理后台 -", "")
                .replace("管理后台-", "")
                .replace("管理后台", "")
                .replace("APP -", "")
                .replace("用户 APP -", "")
                .replace("-", "")
                .trim();
        return getModulePrefix(targetClass) + " " + defaultIfBlank(tagName, targetClass.getSimpleName());
    }

    private String getModulePrefix(Class<?> targetClass) {
        String packageName = targetClass.getPackage().getName();
        if (packageName.contains(".module.hotel.")) {
            return "HOTEL";
        }
        if (packageName.contains(".module.infra.")) {
            return "INFRA";
        }
        if (packageName.contains(".module.system.")) {
            return "SYSTEM";
        }
        return "ADMIN";
    }

    private String buildSubType(Method method, HttpServletRequest request) {
        Operation operation = AnnotationUtils.findAnnotation(method, Operation.class);
        if (operation != null && StrUtil.isNotBlank(operation.summary())) {
            return operation.summary().trim();
        }
        return request.getMethod() + " " + method.getName();
    }

    private Long buildBizId(HttpServletRequest request, Object[] args, Object result) {
        Long resultBizId = extractBizIdFromResult(result);
        if (resultBizId != null) {
            return resultBizId;
        }
        Long requestBizId = extractBizIdFromRequest(request);
        if (requestBizId != null) {
            return requestBizId;
        }
        Long argsBizId = extractBizIdFromArgs(args);
        return argsBizId != null ? argsBizId : DEFAULT_BIZ_ID;
    }

    private Long extractBizIdFromResult(Object result) {
        if (result instanceof CommonResult) {
            Object data = ((CommonResult<?>) result).getData();
            return toLong(data);
        }
        return toLong(result);
    }

    private Long extractBizIdFromRequest(HttpServletRequest request) {
        for (String candidate : BIZ_ID_FIELD_CANDIDATES) {
            String value = request.getParameter(candidate);
            Long id = parseFirstLong(value);
            if (id != null) {
                return id;
            }
        }
        Map<String, String[]> parameterMap = request.getParameterMap();
        for (Map.Entry<String, String[]> entry : parameterMap.entrySet()) {
            if (entry.getKey() != null && entry.getKey().endsWith("Id")) {
                Long id = parseFirstLong(entry.getValue() != null && entry.getValue().length > 0 ? entry.getValue()[0] : null);
                if (id != null) {
                    return id;
                }
            }
        }
        return null;
    }

    private Long extractBizIdFromArgs(Object[] args) {
        if (args == null) {
            return null;
        }
        for (Object arg : args) {
            Long id = extractBizIdFromObject(arg, new IdentityHashMap<>());
            if (id != null) {
                return id;
            }
        }
        return null;
    }

    private Long extractBizIdFromObject(Object object, IdentityHashMap<Object, Boolean> visited) {
        if (object == null || shouldSkipValue(object)) {
            return null;
        }
        Long simpleValue = toLong(object);
        if (simpleValue != null) {
            return simpleValue;
        }
        if (visited.containsKey(object)) {
            return null;
        }
        visited.put(object, Boolean.TRUE);

        if (object instanceof Collection) {
            for (Object item : (Collection<?>) object) {
                Long id = extractBizIdFromObject(item, visited);
                if (id != null) {
                    return id;
                }
            }
            return null;
        }
        if (object.getClass().isArray()) {
            int length = Array.getLength(object);
            for (int i = 0; i < length; i++) {
                Long id = extractBizIdFromObject(Array.get(object, i), visited);
                if (id != null) {
                    return id;
                }
            }
            return null;
        }
        if (object instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) object;
            for (String candidate : BIZ_ID_FIELD_CANDIDATES) {
                Long id = extractBizIdFromObject(map.get(candidate), visited);
                if (id != null) {
                    return id;
                }
            }
            return null;
        }

        for (String candidate : BIZ_ID_FIELD_CANDIDATES) {
            Field field = findField(object.getClass(), candidate);
            if (field == null) {
                continue;
            }
            Object value = getFieldValue(field, object);
            Long id = extractBizIdFromObject(value, visited);
            if (id != null) {
                return id;
            }
        }
        return null;
    }

    private Field findField(Class<?> clazz, String fieldName) {
        Class<?> searchType = clazz;
        while (searchType != null && searchType != Object.class) {
            try {
                Field field = searchType.getDeclaredField(fieldName);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                searchType = searchType.getSuperclass();
            }
        }
        return null;
    }

    private Object getFieldValue(Field field, Object object) {
        try {
            return field.get(object);
        } catch (IllegalAccessException ignored) {
            return null;
        }
    }

    private Long toLong(Object value) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        if (value instanceof CharSequence) {
            return parseFirstLong(value.toString());
        }
        return null;
    }

    private Long parseFirstLong(String value) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        String[] items = value.split(",");
        for (String item : items) {
            String text = item == null ? null : item.trim();
            if (StrUtil.isBlank(text)) {
                continue;
            }
            try {
                return Long.parseLong(text);
            } catch (NumberFormatException ignored) {
                // 继续尝试下一个
            }
        }
        return null;
    }

    private String buildAction(String subType, HttpServletRequest request, Long bizId) {
        return limit(subType + "成功" + (bizId == null || bizId == 0 ? "" : "，业务编号：" + bizId), ACTION_MAX_LENGTH);
    }

    private boolean isStoreBusinessRequest(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri != null && (uri.contains("/hotel/") || uri.contains("/iot/"));
    }

    private String buildExtra(ProceedingJoinPoint joinPoint, Method method, Class<?> targetClass, HttpServletRequest request) {
        Map<String, Object> extra = new LinkedHashMap<>();
        extra.put("controller", targetClass.getName());
        extra.put("method", method.getName());
        extra.put("requestMethod", request.getMethod());
        extra.put("requestUri", request.getRequestURI());
        // Do not serialize arbitrary Controller DTOs: nested API secrets or personal data can leak.
        // Detailed business diffs belong in explicitly reviewed @LogRecord templates.
        extra.put("auditSource", "controller-fallback");
        return limit(JsonUtils.toJsonString(extra), EXTRA_MAX_LENGTH);
    }

    private Map<String, Object> sanitizeRequestParameterMap(HttpServletRequest request) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, String[]> entry : request.getParameterMap().entrySet()) {
            String key = entry.getKey();
            if (isSensitive(key)) {
                result.put(key, "******");
                continue;
            }
            String[] values = entry.getValue();
            if (values == null || values.length == 0) {
                result.put(key, null);
            } else if (values.length == 1) {
                result.put(key, limit(values[0], 300));
            } else {
                result.put(key, Arrays.asList(values));
            }
        }
        return result;
    }

    private Map<String, Object> sanitizeMethodArgs(MethodSignature signature, Object[] args) {
        Map<String, Object> result = new LinkedHashMap<>();
        String[] parameterNames = signature.getParameterNames();
        if (args == null) {
            return result;
        }
        for (int i = 0; i < args.length; i++) {
            Object arg = args[i];
            if (shouldSkipValue(arg)) {
                continue;
            }
            String name = parameterNames != null && parameterNames.length > i ? parameterNames[i] : "arg" + i;
            result.put(name, sanitizeValue(name, arg, new IdentityHashMap<>()));
        }
        return result;
    }

    private Object sanitizeValue(String fieldName, Object value, IdentityHashMap<Object, Boolean> visited) {
        if (value == null) {
            return null;
        }
        if (isSensitive(fieldName)) {
            return "******";
        }
        if (value instanceof MultipartFile) {
            MultipartFile file = (MultipartFile) value;
            return "MultipartFile(filename=" + file.getOriginalFilename() + ", size=" + file.getSize() + ")";
        }
        if (isSimpleValue(value)) {
            return value;
        }
        if (shouldSkipValue(value)) {
            return null;
        }
        if (visited.containsKey(value)) {
            return "[circular]";
        }
        visited.put(value, Boolean.TRUE);

        if (value instanceof Collection) {
            List<Object> list = new ArrayList<>();
            int index = 0;
            for (Object item : (Collection<?>) value) {
                if (index++ >= 20) {
                    list.add("...more");
                    break;
                }
                list.add(sanitizeValue(fieldName, item, visited));
            }
            return list;
        }
        if (value.getClass().isArray()) {
            List<Object> list = new ArrayList<>();
            int length = Math.min(Array.getLength(value), 20);
            for (int i = 0; i < length; i++) {
                list.add(sanitizeValue(fieldName, Array.get(value, i), visited));
            }
            if (Array.getLength(value) > 20) {
                list.add("...more");
            }
            return list;
        }
        if (value instanceof Map) {
            Map<?, ?> source = (Map<?, ?>) value;
            Map<String, Object> map = new LinkedHashMap<>();
            int index = 0;
            for (Map.Entry<?, ?> entry : source.entrySet()) {
                if (index++ >= 30) {
                    map.put("...more", true);
                    break;
                }
                String key = String.valueOf(entry.getKey());
                map.put(key, sanitizeValue(key, entry.getValue(), visited));
            }
            return map;
        }
        return limit(JsonUtils.toJsonString(value), 1200);
    }

    private boolean shouldSkipValue(Object value) {
        return value instanceof ServletRequest || value instanceof ServletResponse;
    }

    private boolean isSimpleValue(Object value) {
        return value instanceof CharSequence
                || value instanceof Number
                || value instanceof Boolean
                || value instanceof Character
                || value instanceof Date
                || value instanceof Enum
                || value instanceof BigDecimal
                || value instanceof BigInteger
                || value instanceof TemporalAccessor;
    }

    private boolean isSensitive(String fieldName) {
        if (fieldName == null) {
            return false;
        }
        String lowerName = fieldName.toLowerCase(Locale.ROOT);
        for (String sensitiveFieldName : SENSITIVE_FIELD_NAMES) {
            if (lowerName.contains(sensitiveFieldName.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private String defaultIfBlank(String value, String defaultValue) {
        return StrUtil.isBlank(value) ? defaultValue : value;
    }

    private String limit(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength) + "...";
    }
}
