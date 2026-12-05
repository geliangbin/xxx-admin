package com.nexloko.lkl.module.hotel.controller.admin.iot;

/**
 * 遗留接口停用占位类，仅用于无法删除源文件而必须“直接复制覆盖”的场景。
 *
 * 不添加任何 Spring Controller / RequestMapping 注解或其它接口映射。
 * 工厂网关对时统一使用 FactoryGatewaySyncInternalController：
 * POST /internal/factory-gateway/sync/start
 * POST /internal/factory-gateway/sync/status
 *
 * 推荐直接删除此文件；本类不再持有任何业务功能。
 */
@Deprecated
public final class FactoryGatewayInternalController {
    private FactoryGatewayInternalController() {
        // no instance
    }
}
