
package com.nexloko.lkl.framework.iot.core.command;

public interface GatewayCommandEncoder {

    boolean supports(int cmdType,int cmdSubType);


    byte[] encode(GatewayCommandContext context);
}
