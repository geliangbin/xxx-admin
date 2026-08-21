package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import org.springframework.stereotype.Component;
import javax.annotation.Resource;
import java.util.List;

@Component
public class UplinkEventDispatcher {
 @Resource
 private List<UplinkEventProcessor> processors;
 public void dispatch(UplinkEventContext c){

  processors.stream().filter(p->p.support(c)).forEach(p->p.process(c));
 }
}
