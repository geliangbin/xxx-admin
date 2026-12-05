package com.nexloko.lkl.module.hotel.notice;

import cn.hutool.crypto.SecureUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/**
 * Shared landing page for WeChat service-account notifications addressed to hotel staff.
 */
@Slf4j
@Component
public class StaffNotificationDetailLink {
    private static final Pattern PROFILE = Pattern.compile("[a-z][a-z0-9_-]{0,31}");
    private static final Set<String> ENVIRONMENT_PROFILES =
            Set.of("prod", "production", "test", "stage", "staging", "dev", "development", "local");

    private final URI route;
    private final String profile;

    public StaffNotificationDetailLink(Environment environment,
                                       @Value("${lkl.notification.staff-detail-default-url:}") String defaultRoute,
                                       @Value("${lkl.notification.staff-detail-url:}") String configuredRoute,
                                       @Value("${lkl.notification.staff-detail-environment:}") String configuredProfile) {
        String override = configuredRoute.trim();
        String effectiveRoute = environment.acceptsProfiles(Profiles.of("prod", "production")) || override.isEmpty()
                ? defaultRoute.trim() : override;
        route = effectiveRoute.isEmpty() ? null : parseRoute(effectiveRoute);
        profile = resolveProfile(environment, configuredProfile.trim());
    }

    boolean isAvailable() {
        return route != null;
    }

    String business(long storeId, long eventId) {
        return build("noticeStoreId", "noticeEventId", storeId, eventId);
    }

    public String alert(Long storeId, Long eventId) {
        return storeId == null || eventId == null ? null
                : build("alertStoreId", "alertEventId", storeId, eventId);
    }

    public void requireSameProfile(String requestedProfile) {
        if (requestedProfile == null) {
            return;
        }
        if (!PROFILE.matcher(requestedProfile).matches()) {
            throw invalidParamException("通知环境参数无效");
        }
        if (!profile.equals(requestedProfile)) {
            throw invalidParamException("通知来自其他环境，请在对应环境的管理后台查看");
        }
    }

    private String build(String storeParam, String eventParam, long storeId, long eventId) {
        if (route == null || storeId <= 0 || eventId <= 0) {
            return null;
        }
        return route.toASCIIString() + "?" + storeParam + "=" + storeId + "&" + eventParam + "=" + eventId
                + "&notificationProfile=" + profile;
    }

    private static String resolveProfile(Environment environment, String override) {
        if (!override.isEmpty()) {
            if (PROFILE.matcher(override).matches()) {
                return override;
            }
            log.warn("服务号通知环境标识配置无效，使用 Spring 运行环境");
        }
        String[] active = environment.getActiveProfiles();
        String[] effective = active.length == 0 ? environment.getDefaultProfiles() : active;
        // Later profile-specific settings can override earlier deployment profiles.
        for (int index = effective.length - 1; index >= 0; index--) {
            if (ENVIRONMENT_PROFILES.contains(effective[index])) {
                return effective[index];
            }
        }
        List<String> sorted = Arrays.stream(effective).distinct().sorted().toList();
        if (sorted.size() == 1 && PROFILE.matcher(sorted.get(0)).matches()) {
            return sorted.get(0);
        }
        return sorted.isEmpty() ? "default" : "profiles-" + SecureUtil.sha256(String.join(",", sorted)).substring(0, 20);
    }

    private static URI parseRoute(String value) {
        try {
            URI candidate = URI.create(value);
            if ("https".equalsIgnoreCase(candidate.getScheme()) && candidate.getHost() != null
                    && candidate.getUserInfo() == null && candidate.getRawQuery() == null
                    && candidate.getRawFragment() == null && candidate.getPath() != null
                    && candidate.getPath().length() > 1) {
                return candidate;
            }
        } catch (IllegalArgumentException ignored) {
            // Keep a malformed route out of outgoing messages.
        }
        log.warn("服务号通知详情链接配置无效");
        return null;
    }
}
