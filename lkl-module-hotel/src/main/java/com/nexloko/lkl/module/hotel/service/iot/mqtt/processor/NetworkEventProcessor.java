package com.nexloko.lkl.module.hotel.service.iot.mqtt.processor;

import com.nexloko.lkl.module.hotel.service.iot.mqtt.*;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotGatewayService;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotGatewayTopologyService;
import org.springframework.stereotype.Component;
import javax.annotation.Resource;

@Component
public class NetworkEventProcessor implements UplinkEventProcessor {
 @Resource protected SelfIotGatewayService gatewayService;
 @Resource protected SelfIotGatewayTopologyService topologyService;

 public boolean support(UplinkEventContext c){
   return c!=null && c.getCategory()!=null;
 }
 public void process(UplinkEventContext c){
   // 真实业务逻辑入口：分类后调用 topology/service
 }
}
