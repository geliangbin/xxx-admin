package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import com.nexloko.lkl.framework.iot.core.LklMqttMessage;
import com.nexloko.lkl.framework.iot.core.LklMqttMessageHandler;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

@Component
public class LklGatewayMqttUpstreamMessageHandler
        implements LklMqttMessageHandler {

    @Resource
    private UplinkEventDispatcher dispatcher;

    @Resource
    private UplinkEventCategoryResolver categoryResolver;


    @Override
    public boolean supports(LklMqttMessage message) {
        return message != null
                && message.getTopicInfo() != null
                && message.getTopicInfo().isEvent();
    }


    @Override
    public void handle(LklMqttMessage message) {

        LklGatewayMqttFrame frame =
                LklGatewayMqttFrameCodec.parseUplink(
                        message.getPayload()
                );


        UplinkEventContext context =
                UplinkEventContext.from(
                        frame,
                        categoryResolver
                );


        dispatcher.dispatch(context);
    }
}
