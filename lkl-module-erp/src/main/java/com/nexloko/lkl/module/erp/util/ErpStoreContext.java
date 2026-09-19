package com.nexloko.lkl.module.erp.util;

import cn.hutool.core.util.StrUtil;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;

/**
 * ERP 门店上下文
 *
 * <p>从请求头中读取当前前端选择的门店 ID，用于：</p>
 * <ol>
 *     <li>列表查询：PageReqVO 未显式传 storeId 时，兜底按当前门店过滤；</li>
 *     <li>新增单据：未显式传 storeId 时，冗余写入当前门店，保证数据归属。</li>
 * </ol>
 *
 * <p>前端 axios 拦截器已统一携带该请求头，见
 * {@code lkl-admin-vue3/src/config/axios/service.ts}。</p>
 *
 * @author lkl
 */
public class ErpStoreContext {

    /**
     * 前端 Axios 自动携带的门店请求头
     */
    public static final String HEADER_STORE_ID = "X-Store-Id";

    private ErpStoreContext() {
    }

    /**
     * 获取当前请求头中的门店 ID
     *
     * @return 门店 ID，未携带或非法时返回 null
     */
    public static Long getStoreId() {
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
