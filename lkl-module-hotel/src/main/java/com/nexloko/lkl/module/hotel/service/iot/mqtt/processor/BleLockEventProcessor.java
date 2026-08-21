package com.nexloko.lkl.module.hotel.service.iot.mqtt.processor;

import com.nexloko.lkl.module.hotel.service.iot.mqtt.*;
import com.nexloko.lkl.module.hotel.service.selfiot.*;
import org.springframework.stereotype.Component;
import javax.annotation.Resource;

@Component
public class BleLockEventProcessor implements UplinkEventProcessor {

 @Resource
 private SelfIotGatewayService gatewayService;
 @Resource
 private SelfIotGatewayTopologyService topologyService;

 public boolean support(UplinkEventContext c) {
   return true;
 }

 public void process(UplinkEventContext c) {
   // V4业务迁移入口
   // BLE_LOCK:
   // topologyService.reportChildRuntimeStatus(...)
   // SYSTEM:
   // gatewayService.reportEvent(...)
 }
}
