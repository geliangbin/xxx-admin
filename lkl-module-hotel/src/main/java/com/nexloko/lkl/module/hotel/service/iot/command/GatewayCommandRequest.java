package com.nexloko.lkl.module.hotel.service.iot.command;

import lombok.Data;

/**
 * 统一网关控制命令请求。
 *
 * <p>本对象只描述“要向哪个网关、哪个目标设备发送什么业务动作”。
 * 门店权限、设备拓扑、在线状态等业务校验由调用方在进入公共命令 Service 前完成。</p>
 */
@Data
public class GatewayCommandRequest {

    private Long storeId;
    private Long roomId;
    private Long bindId;
    private Long deviceId;
    private String deviceMac;
    private Long gatewayDeviceId;
    private String gatewayMac;

    private String commandType;
    private String commandName;
    private String action;
    private String sourceType;
    /** 调用渠道；为空时由服务端根据认证上下文与请求路径推断。 */
    private String sourceChannel;
    private Object payload;

    /** 指定4B protocol commandId；为空时由公共 Service 统一生成。 */
    private Long requestedProtocolCommandId;

    /** 命令过期秒数。 */
    private Integer expireSeconds;

    /** 创建命令时写入的说明；为空时使用统一默认文案。 */
    private String resultMsg;
}
