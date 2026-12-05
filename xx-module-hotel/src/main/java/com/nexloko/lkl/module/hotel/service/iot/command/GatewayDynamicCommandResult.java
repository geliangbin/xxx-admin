package com.nexloko.lkl.module.hotel.service.iot.command;

import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import lombok.AllArgsConstructor;
import lombok.Data;

/** 统一显式协议指令提交结果。 */
@Data
@AllArgsConstructor
public class GatewayDynamicCommandResult {
    /** 调用公共记录服务前构造的命令对象。 */
    private SelfIotCommandDO command;
    /** 公共记录服务返回的持久化命令对象。 */
    private SelfIotCommandDO persistedCommand;
    /** 实际0x50协议帧。 */
    private LklGatewayMqttFrame frame;
}
