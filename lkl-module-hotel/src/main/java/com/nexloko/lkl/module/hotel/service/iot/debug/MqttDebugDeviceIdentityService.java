package com.nexloko.lkl.module.hotel.service.iot.debug;

import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayMqttDebugDeviceIdentityRespVO;

/**
 * MQTT 调试台设备身份识别服务。
 *
 * <p>只负责 h_device/h_device_model 的身份识别，不负责房间绑定，也不负责 EMQX
 * 会话在线查询。这样可以保持 F0/04 调试关系与正式酒店拓扑解耦。</p>
 */
public interface MqttDebugDeviceIdentityService {

    String EXPECTED_GATEWAY = "GATEWAY";
    String EXPECTED_LOCK = "LOCK";

    LklGatewayMqttDebugDeviceIdentityRespVO identify(String mac, String expectedType);

    LklGatewayMqttDebugDeviceIdentityRespVO requireGateway(String mac);

    LklGatewayMqttDebugDeviceIdentityRespVO requireLock(String mac);
}
