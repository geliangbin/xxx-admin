package com.nexloko.lkl.module.hotel.service.selfiot.impl;

import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotCommandDispatcher;
import lombok.extern.slf4j.Slf4j;

/**
 * 自有 IoT 命令下发空实现。
 *
 * <p>作用：</p>
 * <ul>
 *     <li>未启用真实 HTTP 下发时兜底；</li>
 *     <li>只记录日志，不真正请求网关控制服务；</li>
 *     <li>保证项目启动时一定有 SelfIotCommandDispatcher 可用。</li>
 * </ul>
 *
 * <p>注意：这个类不要加 @Component，也不要加 @ConditionalOnMissingBean。</p>
 * <p>Bean 由 SelfIotCommandDispatcherConfiguration 统一创建。</p>
 */
@Slf4j
public class NoopSelfIotCommandDispatcher implements SelfIotCommandDispatcher {

    @Override
    public boolean dispatch(SelfIotCommandDO command) {
        if (command == null) {
            log.warn("[SelfIotCommandDispatcher][Noop][command为空，不下发]");
            return false;
        }

        log.info("[SelfIotCommandDispatcher][Noop][仅落库不真实下发][commandNo={}, storeId={}, roomId={}, bindId={}, deviceId={}, deviceMac={}, gatewayDeviceId={}, gatewayMac={}, type={}, action={}, payload={}]",
                command.getCommandNo(),
                command.getStoreId(),
                command.getRoomId(),
                command.getBindId(),
                command.getDeviceId(),
                command.getDeviceMac(),
                command.getGatewayDeviceId(),
                command.getGatewayMac(),
                command.getCommandType(),
                command.getAction(),
                command.getPayloadJson());

        return true;
    }

}
