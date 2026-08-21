package com.nexloko.lkl.module.hotel.service.iot.command;

import org.springframework.stereotype.Component;
import javax.annotation.Resource;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;

@Component
public class CommandAckMatcher {
 @Resource
 private SelfIotCommandMapper mapper;

 public void match(String commandNo,Integer status,String msg){
   // selectByCommandNo
   // update ACK status
 }
}
