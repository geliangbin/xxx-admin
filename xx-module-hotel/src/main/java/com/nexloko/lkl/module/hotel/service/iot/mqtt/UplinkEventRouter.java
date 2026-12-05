
package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import java.util.List;
import java.util.Map;

public class UplinkEventRouter {
    private final List<UplinkEventHandler> handlers;

    public UplinkEventRouter(List<UplinkEventHandler> handlers){
        this.handlers=handlers;
    }

    public void route(Map<String,Object> event){
        handlers.stream()
            .filter(h->h.support(event))
            .forEach(h->h.handle(event));
    }
}
