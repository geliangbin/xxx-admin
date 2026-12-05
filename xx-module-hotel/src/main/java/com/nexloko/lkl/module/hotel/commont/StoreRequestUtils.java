package com.nexloko.lkl.module.hotel.commont;

import cn.hutool.core.util.StrUtil;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;

/**
 * 门店请求工具类
 *
 * 用于从请求头中读取当前前端选择的门店 ID。
 */
public class StoreRequestUtils {

    /**
     * 前端 Axios 自动携带的门店请求头
     */
    public static final String HEADER_STORE_ID = "X-Store-Id";

    private StoreRequestUtils() {
    }

    /**
     * 获取当前请求头中的门店 ID
     */
    public static Long getRequestStoreId() {
        HttpServletRequest request = getRequest();
        if (request == null) {
            return null;
        }

        String storeIdStr = request.getHeader(HEADER_STORE_ID);
        if (StrUtil.isBlank(storeIdStr)) {
            return null;
        }

        try {
            return Long.valueOf(storeIdStr);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static HttpServletRequest getRequest() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();

        if (!(attributes instanceof ServletRequestAttributes)) {
            return null;
        }

        return ((ServletRequestAttributes) attributes).getRequest();
    }

}