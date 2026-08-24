
package com.nexloko.lkl.framework.iot.core.command;

import java.util.List;

public class GatewayCommandEncoderRegistry {
    private final List<GatewayCommandEncoder> encoders;
    public GatewayCommandEncoderRegistry(List<GatewayCommandEncoder> encoders){
        this.encoders=encoders;
    }

    public byte[] encode(GatewayCommandContext context){
        return encoders.stream()
                .filter(e->e.supports(context.getCmdType(),context.getCmdSubType()))
                .findFirst()
                .orElseThrow(()->new IllegalArgumentException(
                    "unsupported gateway command:"+context.getCmdType()+"/"+context.getCmdSubType()))
                .encode(context);
    }
}
