package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Data
public class UplinkEventContext {

    private String gatewayMac;

    private Integer logType;

    private Integer logSubType;

    private String category;

    private LocalDateTime reportTime;

    private Map<String,Object> payload;


    public static UplinkEventContext from(
            LklGatewayMqttFrame f,
            UplinkEventCategoryResolver resolver) {

        UplinkEventContext c = new UplinkEventContext();

        c.gatewayMac = f.getGatewayMac();
        c.logType = f.getCommandType();
        c.logSubType = f.getCommandSubType();

        c.category = resolver.resolve(
                c.logType,
                c.logSubType
        );

        c.reportTime = LocalDateTime.now();

        c.payload = new LinkedHashMap<>();
        c.payload.put("gatewayMac", c.gatewayMac);
        c.payload.put("logType", c.logType);
        c.payload.put("logSubType", c.logSubType);
        c.payload.put("eventCategory", c.category);
        c.payload.put("contentHex", f.getContentHex());

        return c;
    }
}
