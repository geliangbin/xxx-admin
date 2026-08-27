package com.nexloko.lkl.module.hotel.service.iot.command;

import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 使用0x51帧的4字节logId匹配0x50下行commandId。
 */
@Slf4j
@Component
public class CommandAckMatcher {

    @Resource
    private SelfIotCommandMapper mapper;

    /**
     * @return 唯一匹配并更新成功时返回commandNo；主动上报、无匹配或匹配歧义时返回null。
     */
    @Transactional(rollbackFor = Exception.class)
    public String match(String gatewayMac,
                        Long protocolCommandId,
                        String resultCode,
                        String resultMsg,
                        String resultJson) {
        return match(gatewayMac, protocolCommandId, true, resultCode, resultMsg, resultJson);
    }

    @Transactional(rollbackFor = Exception.class)
    public String match(UplinkEventContext context, String resultJson) {
        if (context == null) {
            return null;
        }
        AckResult result = inferAckResult(context);
        return match(context.getGatewayMac(), context.getLogId(), result.success,
                result.code, result.message, resultJson);
    }

    @Transactional(rollbackFor = Exception.class)
    public String match(String gatewayMac,
                        Long protocolCommandId,
                        boolean success,
                        String resultCode,
                        String resultMsg,
                        String resultJson) {
        List<SelfIotCommandDO> candidates =
                mapper.selectPendingByGatewayMacAndProtocolCommandId(gatewayMac, protocolCommandId);
        if (candidates.isEmpty()) {
            return null;
        }
        if (candidates.size() > 1) {
            log.warn("[LKL网关MQTT回执][匹配歧义，拒绝误更新][gatewayMac={}, protocolCommandId={}, commandNos={}]",
                    gatewayMac, protocolCommandId,
                    candidates.stream().map(SelfIotCommandDO::getCommandNo)
                            .collect(Collectors.toList()));
            return null;
        }

        SelfIotCommandDO command = candidates.get(0);
        command.setStatus(success ? 2 : 3);
        command.setAckTime(LocalDateTime.now());
        command.setResultCode(resultCode);
        command.setResultMsg(resultMsg);
        command.setResultJson(resultJson);
        mapper.updateById(command);
        log.info("[LKL网关MQTT回执][匹配完成][commandNo={}, gatewayMac={}, protocolCommandId={}, success={}, resultCode={}]",
                command.getCommandNo(), gatewayMac, protocolCommandId, success, resultCode);
        return command.getCommandNo();
    }

    private AckResult inferAckResult(UplinkEventContext context) {
        Map<String, Object> payload = context.getPayload();
        Object codeValue = payload == null ? null : payload.get("resultCode");
        if (codeValue != null) {
            Integer code = toInteger(codeValue);
            boolean success = code == null || code == 0 || code == 1;
            return new AckResult(success,
                    success ? "ACK_SUCCESS" : "ACK_FAILED_" + code,
                    context.getEventName());
        }
        // 协议文档中 C2/07 是升级失败事件，其它能按 logId 命中命令的事件按成功回执处理。
        if (context.getLogType() != null && context.getLogType() == 0xC2
                && context.getLogSubType() != null && context.getLogSubType() == 0x07) {
            return new AckResult(false, context.getLogTypeHex() + "/" + context.getLogSubTypeHex(), context.getEventName());
        }
        return new AckResult(true, context.getLogTypeHex() + "/" + context.getLogSubTypeHex(), context.getEventName());
    }

    private Integer toInteger(Object value) {
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        try {
            String text = String.valueOf(value).trim();
            if (text.startsWith("0x") || text.startsWith("0X")) {
                return Integer.parseInt(text.substring(2), 16);
            }
            return Integer.parseInt(text);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static class AckResult {
        private final boolean success;
        private final String code;
        private final String message;

        private AckResult(boolean success, String code, String message) {
            this.success = success;
            this.code = code;
            this.message = message;
        }
    }
}
