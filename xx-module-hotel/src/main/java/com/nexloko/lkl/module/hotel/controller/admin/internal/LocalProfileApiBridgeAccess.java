package com.nexloko.lkl.module.hotel.controller.admin.internal;

import javax.servlet.http.HttpServletRequest;

/**
 * profileapi -> lkl-admin: 无 Token 的内部接口仅接受同机直连请求。
 * 此校验不信任 Host / X-Forwarded-For，更不能将内部开锁路径代理到公网。
 */
public final class LocalProfileApiBridgeAccess {

    private LocalProfileApiBridgeAccess() { }

    public static boolean isLocal(HttpServletRequest request, int port) {
        if (request == null || request.getLocalPort() != port) {
            return false;
        }
        // 禁止来自本机反向代理的常见转发头；仅承认 TCP 对端和本地监听地址。
        for (String header : new String[]{"Forwarded", "X-Forwarded-For", "X-Real-IP",
                "X-Forwarded-Host", "X-Original-For", "X-Envoy-External-Address"}) {
            if (request.getHeader(header) != null) {
                return false;
            }
        }
        // 本需求指定 IPv4 127.0.0.1；不信任客户端可伪造的请求头。
        return "127.0.0.1".equals(request.getRemoteAddr())
                && "127.0.0.1".equals(request.getLocalAddr());
    }
}
