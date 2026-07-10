package com.nexloko.lkl.module.hotel.service.selfiot;

import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;

/**
 * 自有设备命令下发适配层。
 *
 * <p>职责边界：</p>
 * <ul>
 *     <li>业务 Service 负责创建命令、落库、更新命令状态；</li>
 *     <li>Dispatcher 只负责把命令投递到真实通道；</li>
 *     <li>当前可以走 HTTP 调内部蓝牙网关控制服务；</li>
 *     <li>后续可以替换成 MQTT、Kafka、Netty，不影响业务 Service。</li>
 * </ul>
 */
public interface SelfIotCommandDispatcher {

    /**
     * 下发命令。
     *
     * @param command 命令记录
     * @return true 表示已成功投递到消息通道，不代表设备真实执行成功
     */
    boolean dispatch(SelfIotCommandDO command);

}


