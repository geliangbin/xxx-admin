package com.nexloko.lkl.module.hotel.service.iot.gatewaylog;

import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Resolves the caller/channel metadata once at command creation time. */
public final class GatewayAuditContextResolver {

    private GatewayAuditContextResolver() { }

    public static Map<String, Object> resolve(String explicitChannel) {
        Map<String, Object> result = new LinkedHashMap<>();
        Long operatorId = SecurityFrameworkUtils.getLoginUserId();
        String operatorName = operatorId == null ? null : SecurityFrameworkUtils.getLoginUserDisplayName();
        result.put("operatorId", operatorId);
        result.put("operatorName", operatorName);
        // Anonymous MQTT debug calls have no login user; keep this explicit in Mongo audit metadata.
        result.put("anonymousAccess", operatorId == null);
        result.put("authMode", operatorId == null ? "ANONYMOUS" : "AUTHENTICATED");

        HttpServletRequest request = currentRequest();
        String uri = request == null ? null : request.getRequestURI();
        String channel = normalizeChannel(explicitChannel);
        if (channel == null) channel = resolveChannel(uri, request);
        result.put("sourceChannel", channel);
        result.put("requestId", request == null ? UUID.randomUUID().toString()
                : firstNonBlank(request.getHeader("X-Request-Id"), request.getHeader("X-Correlation-Id"), UUID.randomUUID().toString()));
        if (uri != null) result.put("requestUri", uri);
        if (request != null) {
            String appId = firstNonBlank(request.getHeader("appId"), request.getParameter("appId"));
            if ("THIRD_PARTY".equals(channel) && appId != null && !appId.isBlank()) {
                result.put("externalAppId", appId.trim());
            }
            String clientIp = firstNonBlank(request.getHeader("X-Real-IP"), request.getRemoteAddr());
            if (clientIp != null) result.put("clientIp", clientIp);
        }
        return result;
    }

    /**
     * 门锁日志的业务来源由已授权的路由确定。HTTP 客户端传入的渠道标记不能覆盖路由。
     * 无 Servlet 请求的重试使用命令创建时保存的服务端渠道。
     */
    public static String lockLogSource(Map<?, ?> audit) {
        if (audit == null || "FACTORY".equals(audit.get("sourceChannel"))) return null;
        Object value = audit.get("requestUri");
        if (value != null) {
            String uri = String.valueOf(value).toLowerCase(Locale.ROOT);
            if (uri.contains("/internal/factory-")) return null;
            if (uri.contains("/admin-api/internal/self-iot/remote-lock/")
                    || uri.contains("/admin-api/internal/beancomm/door-lock/")) return "C";
            if (uri.contains("/app-api/hotel/")) return "B";
            if (uri.contains("/admin-api/")) return "PC";
            return null;
        }
        return switch (String.valueOf(audit.get("sourceChannel"))) {
            case "C_APP" -> "C";
            case "B_APP" -> "B";
            case "PC", "PC_DEBUG" -> "PC";
            default -> null;
        };
    }

    private static HttpServletRequest currentRequest() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof ServletRequestAttributes)) return null;
        return ((ServletRequestAttributes) attributes).getRequest();
    }

    private static String resolveChannel(String uri, HttpServletRequest request) {
        if (uri == null) return "SYSTEM";
        String normalized = uri.toLowerCase(Locale.ROOT);
        if (normalized.contains("/open-api/")) return "THIRD_PARTY";
        String client = request == null ? null : normalizeChannel(request.getHeader("X-Client-Channel"));
        if ("B_APP".equals(client) || "C_APP".equals(client)) return client;
        if (normalized.contains("/admin-api/")) {
            return normalized.contains("/debug/") ? "PC_DEBUG" : "PC";
        }
        // Current AppIotController/AppGatewayStoreController use /hotel/** and are the B端 staff mini-program APIs.
        if (normalized.contains("/hotel/")) return "B_APP";
        if (normalized.contains("/app-api/")) return "APP";
        return "INTERNAL";
    }

    private static String normalizeChannel(String value) {
        if (value == null || value.isBlank()) return null;
        String normalized = value.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        switch (normalized) {
            case "PC": case "PC_DEBUG": case "B_APP": case "C_APP": case "APP":
            case "THIRD_PARTY": case "SYSTEM": case "INTERNAL": case "FACTORY": case "KAFKA_BRIDGE":
                return normalized;
            default:
                return null;
        }
    }

    private static String firstNonBlank(String... values) {
        if (values == null) return null;
        for (String value : values) if (value != null && !value.isBlank()) return value.trim();
        return null;
    }
}
