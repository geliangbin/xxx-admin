package com.nexloko.lkl.module.hotel.service.iot.mqtt.processor;

import com.nexloko.lkl.module.hotel.service.iot.mqtt.*;
import org.springframework.stereotype.Component;
import javax.annotation.Resource;

@Component
public class NetworkEventProcessor implements UplinkEventProcessor {
 @Resource private UplinkEventLogService eventLogService;

 public boolean support(UplinkEventContext c){
   return c != null && "NETWORK".equals(c.getCategory());
 }
 public void process(UplinkEventContext c){
   eventLogService.write(c);
 }
}
