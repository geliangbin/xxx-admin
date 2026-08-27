package com.nexloko.lkl.module.hotel.service.iot.command;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 0x51 业务回执匹配器。
 *
 * <p>不能只使用 gatewayMac + logId：主动心跳、广播、门锁日志也有 logId。
 * 当前只允许协议明确的 C2 系统结果进入 ACK 流程，并校验回显的 cmdType/cmdSubType；
 * C2/04、C2/05 属于 OTA 过程事件，不提前把命令标记成功。</p>
 */
@Slf4j
@Component
public class CommandAckMatcher {

    @Resource
    private SelfIotCommandMapper mapper;

    @Transactional(rollbackFor = Exception.class)
    public String match(String gatewayMac,
                        Long protocolCommandId,
                        String resultCode,
                        String resultMsg,
                        String resultJson) {
        return matchDirect(gatewayMac, protocolCommandId, true, resultCode, resultMsg, resultJson);
    }

    @Transactional(rollbackFor = Exception.class)
    public String match(UplinkEventContext context, String resultJson) {
        if (context == null || context.getLogType() == null || context.getLogType() != 0xC2) {
            return null;
        }
        // OTA准备成功/准备升级只是过程事件，不能提前终结命令；否则后续C2/07失败会无法匹配。
        if (Integer.valueOf(0x04).equals(context.getLogSubType())
                || Integer.valueOf(0x05).equals(context.getLogSubType())) {
            return null;
        }

        List<SelfIotCommandDO> candidates = mapper.selectPendingByGatewayMacAndProtocolCommandId(
                context.getGatewayMac(), context.getLogId());
        if (candidates.isEmpty()) {
            return null;
        }
        if (candidates.size() > 1) {
            log.warn("[LKL网关MQTT回执][匹配歧义，拒绝误更新][gatewayMac={}, protocolCommandId={}, commandNos={}]",
                    context.getGatewayMac(), context.getLogId(),
                    candidates.stream().map(SelfIotCommandDO::getCommandNo).collect(Collectors.toList()));
            return null;
        }

        SelfIotCommandDO command = candidates.get(0);
        ProtocolSignature expected = resolveExpectedSignature(command);
        if (!matchesExpectedAck(expected, context)) {
            log.warn("[LKL网关MQTT回执][logId命中但协议签名不匹配，拒绝误更新][commandNo={}, expected={}, actual={}/{} payload={}]",
                    command.getCommandNo(), expected, context.getLogTypeHex(), context.getLogSubTypeHex(), context.getPayload());
            return null;
        }

        AckResult result = inferAckResult(context);
        int rows = mapper.markAckResult(command.getId(), result.success, LocalDateTime.now(),
                result.code, result.message, resultJson);
        if (rows == 0) {
            log.warn("[LKL网关MQTT回执][迟到ACK或命令已进入终态，不覆盖][commandNo={}, gatewayMac={}, protocolCommandId={}]",
                    command.getCommandNo(), context.getGatewayMac(), context.getLogId());
            return null;
        }
        log.info("[LKL网关MQTT回执][严格匹配完成][commandNo={}, gatewayMac={}, protocolCommandId={}, success={}, resultCode={}]",
                command.getCommandNo(), context.getGatewayMac(), context.getLogId(), result.success, result.code);
        return command.getCommandNo();
    }

    private String matchDirect(String gatewayMac,
                               Long protocolCommandId,
                               boolean success,
                               String resultCode,
                               String resultMsg,
                               String resultJson) {
        List<SelfIotCommandDO> candidates = mapper.selectPendingByGatewayMacAndProtocolCommandId(gatewayMac, protocolCommandId);
        if (candidates.isEmpty()) return null;
        if (candidates.size() > 1) {
            log.warn("[LKL网关MQTT回执][直接回执匹配歧义，拒绝误更新][gatewayMac={}, protocolCommandId={}]",
                    gatewayMac, protocolCommandId);
            return null;
        }
        SelfIotCommandDO command = candidates.get(0);
        int rows = mapper.markAckResult(command.getId(), success, LocalDateTime.now(), resultCode, resultMsg, resultJson);
        return rows > 0 ? command.getCommandNo() : null;
    }

    private boolean matchesExpectedAck(ProtocolSignature expected, UplinkEventContext context) {
        if (expected == null || context.getLogSubType() == null) {
            return false;
        }
        int subType = context.getLogSubType();
        if (subType == 0x03) {
            // UTC对时回执内容是UTC时间，不带命令回显；仅允许F1/0A匹配。
            return expected.type == 0xF1 && expected.subType == 0x0A;
        }
        if (subType < 0x01 || subType > 0x07) {
            return false;
        }
        Map<String, Object> payload = context.getPayload();
        Integer echoType = oneByte(payload == null ? null : payload.get("echoCmdType"));
        Integer echoSubType = oneByte(payload == null ? null : payload.get("echoCmdSubType"));
        return echoType != null && echoSubType != null
                && echoType == expected.type && echoSubType == expected.subType;
    }

    @SuppressWarnings("unchecked")
    private ProtocolSignature resolveExpectedSignature(SelfIotCommandDO command) {
        if (command == null) return null;
        Map<String, Object> payload = Collections.emptyMap();
        if (StrUtil.isNotBlank(command.getPayloadJson())) {
            try {
                Map<String, Object> parsed = JsonUtils.parseObject(command.getPayloadJson(), Map.class);
                if (parsed != null) payload = parsed;
            } catch (Exception ignored) {
                // 继续按action推导；无法证明签名时最终返回null，fail-closed。
            }
        }
        String frameHex = firstText(payload.get("frameHex"), payload.get("payloadHex"));
        if (StrUtil.isNotBlank(frameHex)) {
            try {
                LklGatewayMqttFrame frame = LklGatewayMqttFrameCodec.parseDownlink(LklHexUtils.fromHex(frameHex));
                return new ProtocolSignature(frame.getCommandType(), frame.getCommandSubType());
            } catch (Exception ignored) {
                return null;
            }
        }
        Integer type = oneByte(firstText(payload.get("cmdTypeHex"), payload.get("cmdType")));
        Integer subType = oneByte(firstText(payload.get("cmdSubTypeHex"), payload.get("cmdSubType")));
        if (type != null && subType != null) {
            return new ProtocolSignature(type, subType);
        }
        if ("reboot".equals(command.getAction())) return new ProtocolSignature(0xF2, 0x10);
        if ("upgrade".equals(command.getAction())) return new ProtocolSignature(0xF1, 0x08);
        return null;
    }

    private AckResult inferAckResult(UplinkEventContext context) {
        int subType = context.getLogSubType() == null ? -1 : context.getLogSubType();
        if (subType == 0x07) {
            return new AckResult(false, "C2/07", context.getEventName());
        }
        // C2/01重启成功、C2/02恢复出厂成功、C2/03对时成功、C2/06版本一致无需升级。
        return new AckResult(true, context.getLogTypeHex() + "/" + context.getLogSubTypeHex(), context.getEventName());
    }

    private Integer oneByte(Object value) {
        if (value == null) return null;
        if (value instanceof Number) {
            int number = ((Number) value).intValue();
            return number >= 0 && number <= 255 ? number : null;
        }
        String text = String.valueOf(value).trim();
        if (text.startsWith("0x") || text.startsWith("0X")) text = text.substring(2);
        if (!text.matches("(?i)^[0-9a-f]{1,2}$")) return null;
        return Integer.parseInt(text, 16);
    }

    private String firstText(Object... values) {
        if (values == null) return null;
        for (Object value : values) {
            if (value != null && StrUtil.isNotBlank(String.valueOf(value))) {
                return String.valueOf(value).trim();
            }
        }
        return null;
    }

    private static class ProtocolSignature {
        private final int type;
        private final int subType;
        private ProtocolSignature(int type, int subType) {
            this.type = type;
            this.subType = subType;
        }
        @Override
        public String toString() {
            return String.format("%02X/%02X", type, subType);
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
