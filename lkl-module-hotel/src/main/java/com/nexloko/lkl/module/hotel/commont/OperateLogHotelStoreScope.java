package com.nexloko.lkl.module.hotel.commont;

import com.nexloko.lkl.framework.common.biz.system.logger.OperateLogStoreScope;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;
import java.util.Map;

/** Resolve and authorize the request's store BEFORE crossing an async logging boundary. */
@Component
public class OperateLogHotelStoreScope implements OperateLogStoreScope {
    @Resource
    private UserStoreService userStoreService;

    @Override
    public Long resolveAuthorizedStoreId(HttpServletRequest request, Object[] args) {
        if (request == null) return null;
        String path = request.getRequestURI();
        if (path == null || !(path.contains("/hotel/") || path.contains("/iot/"))) return null;
        // The explicit target store takes precedence over the global UI selection.
        Long storeId = resolveFromArgs(args);
        if (storeId == null) storeId = positiveLong(request.getParameter("storeId"));
        if (storeId == null) storeId = positiveLong(request.getHeader("X-Store-Id"));
        return storeId != null && userStoreService.hasStorePermission(storeId) ? storeId : null;
    }

    @Override
    public boolean hasStorePermission(Long storeId) {
        return storeId != null && storeId > 0 && userStoreService.hasStorePermission(storeId);
    }

    private Long resolveFromArgs(Object[] args) {
        if (args == null) return null;
        for (Object arg : args) {
            if (arg == null) continue;
            if (arg instanceof Map) {
                Long id = positiveLong(((Map<?, ?>) arg).get("storeId"));
                if (id != null) return id;
            }
            // Inspect only a top-level storeId getter; do not walk user DTO graphs.
            if (arg.getClass().getName().startsWith("com.nexloko.lkl.module.")) {
                try {
                    Method getter = arg.getClass().getMethod("getStoreId");
                    Long id = positiveLong(getter.invoke(arg));
                    if (id != null) return id;
                } catch (ReflectiveOperationException ignored) { /* no storeId field */ }
            }
        }
        return null;
    }

    private Long positiveLong(Object raw) {
        if (raw == null) return null;
        try {
            long value = Long.parseLong(String.valueOf(raw));
            return value > 0 ? value : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
