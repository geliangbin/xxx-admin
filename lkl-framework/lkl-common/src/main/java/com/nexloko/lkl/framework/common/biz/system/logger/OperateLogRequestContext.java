package com.nexloko.lkl.framework.common.biz.system.logger;

import com.nexloko.lkl.framework.common.util.servlet.ServletUtils;
import javax.servlet.http.HttpServletRequest;

/** The service may annotate a request's actual business outcome without coupling to the logging aspect. */
public final class OperateLogRequestContext {
    private static final String RESULT_KEY = OperateLogRequestContext.class.getName() + ".result";
    private static final String ACTION_KEY = OperateLogRequestContext.class.getName() + ".action";
    private OperateLogRequestContext() { }

    public static void describe(String result, String action) {
        HttpServletRequest request = ServletUtils.getRequest();
        if (request != null) {
            if (result != null) request.setAttribute(RESULT_KEY, result);
            if (action != null) request.setAttribute(ACTION_KEY, action);
        }
    }
    public static String result(HttpServletRequest request) {
        Object value = request == null ? null : request.getAttribute(RESULT_KEY);
        return value == null ? null : String.valueOf(value);
    }
    public static String action(HttpServletRequest request) {
        Object value = request == null ? null : request.getAttribute(ACTION_KEY);
        return value == null ? null : String.valueOf(value);
    }
}
