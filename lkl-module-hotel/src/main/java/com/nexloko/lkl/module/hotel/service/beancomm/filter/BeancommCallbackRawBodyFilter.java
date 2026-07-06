package com.nexloko.lkl.module.hotel.service.beancomm.filter;

/**
 * 翼数 callback 原始 body 缓存过滤器。
 *
 * <p>当前已经停用，不再注册为 Spring Bean。</p>
 * <p>原因：device-notify 入口改为 {@code @RequestBody String rawBody} 直接接收原始请求体，
 * 在 Controller 内打印入口日志后直接解析成 DTO，不再需要 Filter 提前缓存 request body。</p>
 *
 * <p>保留该类仅用于兼容历史引用/方便回滚；不要再添加 {@code @Component}。</p>
 */
@Deprecated
public final class BeancommCallbackRawBodyFilter {

    private BeancommCallbackRawBodyFilter() {
        // 已停用：不允许实例化
    }
}
