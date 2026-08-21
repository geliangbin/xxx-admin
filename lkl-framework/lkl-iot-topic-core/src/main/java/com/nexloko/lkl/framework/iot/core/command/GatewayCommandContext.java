
package com.nexloko.lkl.framework.iot.core.command;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class GatewayCommandContext {
    private String gatewayMac;
    private int cmdType;
    private int cmdSubType;
    private byte[] content;
}

