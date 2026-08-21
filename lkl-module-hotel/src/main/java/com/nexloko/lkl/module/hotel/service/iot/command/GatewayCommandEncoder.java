package com.nexloko.lkl.module.hotel.service.iot.command;
public interface GatewayCommandEncoder {
 boolean supports(int type,int subType);

 byte[] encode(String mac,byte[] content);
}
