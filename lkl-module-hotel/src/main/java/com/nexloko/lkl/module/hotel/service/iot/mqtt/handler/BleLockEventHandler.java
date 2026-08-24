
package com.nexloko.lkl.module.hotel.service.iot.mqtt.handler;

import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventHandler;
import java.util.Map;

public class BleLockEventHandler implements UplinkEventHandler {
    private static final String CATEGORY="BLE_LOCK";

    @Override
    public boolean support(Map<String,Object> event) {
        return CATEGORY.equals(event.get("eventCategory"));
    }

    @Override
    public void handle(Map<String,Object> event) {
        // TODO: 调用 SelfIotGatewayService.reportEvent 或分类业务处理
    }
}
