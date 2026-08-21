package com.nexloko.lkl.module.hotel.service.iot.command;
import org.springframework.stereotype.Component;
import javax.annotation.Resource;
import java.util.List;

@Component
public class CommandEncoderRegistry {
 @Resource List<GatewayCommandEncoder> encoders;
 public byte[] encode(String mac,int type,int sub,byte[] content){
  return encoders.stream().filter(e->e.supports(type,sub)).findFirst()
   .orElseThrow(()->new IllegalArgumentException("no encoder"))
   .encode(mac,content);
 }
}
