package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** 当前阶段只打印动态解析结果；后续写库时从这里扩展，不需要改协议解析器。 */
@Slf4j
@Component
public class UplinkEventLogService {

    public void write(UplinkEventContext context) {
        if (context == null) return;
        if (!Boolean.TRUE.equals(context.getTopicGatewayMacMatched())) {
            log.warn("[LKL网关MQTT上行][MAC不一致][topic={}, topicGatewayMac={}, frameGatewayMac={}]",
                    context.getTopic(), context.getTopicGatewayMac(), context.getGatewayMac());
        }
        log.info("[LKL网关MQTT上行][动态解析完成] {}", JsonUtils.toJsonString(context.toLogMap()));
    }
}
