package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.List;

@Slf4j
@Component
public class UplinkEventDispatcher {

    @Resource
    private List<UplinkEventProcessor> processors;

    @Resource
    private UplinkEventLogService eventLogService;

    public void dispatch(UplinkEventContext context) {
        if (context == null) return;
        for (UplinkEventProcessor processor : processors) {
            if (processor.support(context)) {
                processor.process(context);
                return;
            }
        }
        log.warn("[LKL网关MQTT上行][没有匹配处理器][cmdType={}, cmdSubType={}, eventName={}]",
                context.getLogTypeHex(), context.getLogSubTypeHex(), context.getEventName());
        eventLogService.write(context);
    }
}
