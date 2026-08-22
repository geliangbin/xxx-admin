package com.nexloko.lkl.module.hotel.service.iot.mqtt.processor;

import com.nexloko.lkl.module.hotel.service.iot.mqtt.*;
import org.springframework.stereotype.Component;
import javax.annotation.Resource;

@Component
public class PowerEventProcessor implements UplinkEventProcessor {
 @Resource private UplinkEventLogService eventLogService;

 public boolean support(UplinkEventContext c) {
   return c != null && "POWER".equals(c.getCategory());
 }

 public void process(UplinkEventContext c) {
   eventLogService.write(c);
 }
}
