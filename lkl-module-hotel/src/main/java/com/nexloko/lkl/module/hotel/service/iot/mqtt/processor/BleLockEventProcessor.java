package com.nexloko.lkl.module.hotel.service.iot.mqtt.processor;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventLogService;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventProcessor;
import com.nexloko.lkl.module.hotel.service.selfiot.impl.SelfIotFirmwareVersionReportService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.Map;

/** BLE门锁事件：先统一落库，再收敛门锁OTA实际版本回执。 */
@Slf4j
@Component
public class BleLockEventProcessor implements UplinkEventProcessor {

    @Resource private UplinkEventLogService eventLogService;
    @Resource private SelfIotFirmwareVersionReportService firmwareVersionReportService;

    @Override
    public boolean support(UplinkEventContext context) {
        return context != null && "BLE_LOCK".equals(context.getCategory());
    }

    @Override
    public void process(UplinkEventContext context) {
        eventLogService.write(context);
        handleDoorLockOtaReply(context);
    }

    /**
     * 平台扩展约定：C4/01 = lockMac(6B) + 门锁日志。
     * 当门锁日志是 JSON 且 type=ota_reply 时，success=true + firmwareVersion 表示OTA完成。
     * 该内层JSON不是上传PDF的标准字段，必须与网关/门锁固件同步约定。
     */
    @SuppressWarnings("unchecked")
    private void handleDoorLockOtaReply(UplinkEventContext context) {
        if (context == null || context.getLogType() == null || context.getLogSubType() == null) return;
        if ((context.getLogType() & 0xFF) != 0xC4 || (context.getLogSubType() & 0xFF) != 0x01) return;
        Map<String, Object> payload = context.getPayload();
        if (payload == null) return;
        String lockMac = text(payload.get("lockMac"));
        String lockLogText = text(payload.get("lockLogText"));
        if (StrUtil.isBlank(lockMac) || StrUtil.isBlank(lockLogText) || !lockLogText.trim().startsWith("{")) return;

        try {
            Map<String, Object> reply = JsonUtils.parseObject(lockLogText, Map.class);
            if (reply == null || !"ota_reply".equalsIgnoreCase(text(reply.get("type")))) return;
            if (!truthy(reply.get("success"))) {
                log.warn("[SelfIotOTA][subdevice-reply-failed][gatewayMac={}, childMac={}, code={}, msg={}]",
                        context.getGatewayMac(), lockMac, reply.get("resultCode"), reply.get("resultMsg"));
                return;
            }
            String firmwareVersion = text(reply.get("firmwareVersion"));
            if (StrUtil.isBlank(firmwareVersion)) {
                log.warn("[SelfIotOTA][subdevice-reply-ignore][gatewayMac={}, childMac={}, reason=missing firmwareVersion]",
                        context.getGatewayMac(), lockMac);
                return;
            }
            if (firmwareVersionReportService.updateSubdeviceByGatewayReport(
                    context.getGatewayMac(), lockMac, firmwareVersion.trim(), context.getReportTime()) == null) {
                log.warn("[SelfIotOTA][subdevice-reply-ignore][gatewayMac={}, childMac={}, reason=topology mismatch]",
                        context.getGatewayMac(), lockMac);
                return;
            }
            log.info("[SelfIotOTA][subdevice-reply-success][gatewayMac={}, childMac={}, firmwareVersion={}]",
                    context.getGatewayMac(), lockMac, firmwareVersion);
        } catch (Exception ex) {
            // 普通门锁日志不是JSON时不应影响主MQTT消费链路。
            log.debug("[SelfIotOTA][subdevice-reply-skip][gatewayMac={}, childMac={}, reason={}]",
                    context.getGatewayMac(), lockMac, ex.getMessage());
        }
    }

    private String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private boolean truthy(Object value) {
        if (value instanceof Boolean) return (Boolean) value;
        if (value instanceof Number) return ((Number) value).intValue() == 1;
        String text = value == null ? "" : String.valueOf(value).trim();
        return "true".equalsIgnoreCase(text) || "1".equals(text) || "success".equalsIgnoreCase(text);
    }
}
