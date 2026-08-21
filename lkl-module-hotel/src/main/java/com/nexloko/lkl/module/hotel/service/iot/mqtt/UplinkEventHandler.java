
package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import java.util.Map;

public interface UplinkEventHandler {
    boolean support(Map<String,Object> event);

    void handle(Map<String,Object> event);
}
