package com.nexloko.lkl.module.hotel.service.iot.command;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import com.nexloko.lkl.module.hotel.service.selfiot.protocol.LklGatewayBleProtocol;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;

/**
 * MQTT 命令 ACK/回读关联策略。
 *
 * <p>统一真实业务下发和 Debug 联调的协议语义，避免只按 gatewayMac + logId 误关联。</p>
 */
@Component
public class CommandAckPolicyResolver {

    public static final String ACK_MODE_STRICT = "STRICT";
    public static final String ACK_MODE_PROGRESS = "PROGRESS";
    public static final String ACK_MODE_READBACK = "READBACK";
    public static final String ACK_MODE_STATE = "STATE";
    public static final String ACK_MODE_TRIGGER = "TRIGGER";
    public static final String ACK_MODE_NONE = "NONE";

    public static final String SOURCE_BUSINESS = "BUSINESS";
    public static final String SOURCE_DEBUG = "DEBUG";
    public static final String SOURCE_SYSTEM = "SYSTEM";

    /** F0/05 调试命令专用 action：一个从机对应一条独立命令。 */
    public static final String ACTION_SEARCH_CHILD_BROADCAST = "search_child_broadcast";

    public String resolveAckMode(SelfIotCommandDO command) {
        ProtocolSignature signature = resolveExpectedSignature(command);
        if (signature == null) {
            // 无法识别的历史/HTTP命令保持原行为：等待显式ACK/超时，避免静默改变现网语义。
            return ACK_MODE_STRICT;
        }
        // C4/01 B0 不回显网关 commandId，但回显目标MAC、A0/A4及3B BLE序列。
        // 远程开锁和预对时均等待本次B0终态；B1绝不可作为命令ACK。
        if (BleRemoteCommandAckSupport.isRemoteAction(command)) return ACK_MODE_STRICT;
        // DEBUG F3/01 的 C4/01 是按门锁 MAC 上报的独立日志，logId 不回显下发 commandId。
        // Broker 接受即结束调试命令的投递状态，不能把异步门锁日志强行关联或判为超时。
        if (signature.type == 0xF3 && signature.subType == 0x01
                && SOURCE_DEBUG.equalsIgnoreCase(command.getSourceType())) return ACK_MODE_NONE;
        // 当前下行解析器/OTA实现已统一：F1/08=语音，F1/09=网关OTA。
        if (signature.type == 0xF1 && signature.subType == 0x09) return ACK_MODE_PROGRESS;
        if ((signature.type == 0xF2 && (signature.subType == 0x10 || signature.subType == 0x11
                || signature.subType == 0x01 || signature.subType == 0x02))
                || (signature.type == 0xF1 && signature.subType == 0x0A)
                || (signature.type == 0xF3 && signature.subType == 0x01)) {
            return ACK_MODE_STRICT;
        }
        // F0/04 不是“Broker接受即完成”：网关会搜索目标BLE设备，随后通过C3/05~06、C5/01上报业务结果。
        // 因此把它定义为有过程事件的终态ACK命令，关系提交必须等设备业务回执。
        if (signature.type == 0xF0 && signature.subType == 0x04) return ACK_MODE_PROGRESS;
        // F0/05 不是单纯“状态类命令”：设备会异步返回 C3/03(已搜索到) 或 C3/04(未搜索到)。
        // 这两个事件的 logId 不保证回显下行 commandId，因此必须保持等待终态，并由 matcher
        // 使用 gatewayMac + 目标从机MAC 做受控语义关联。
        if (signature.type == 0xF0 && signature.subType == 0x05) return ACK_MODE_STRICT;
        if (signature.type == 0xF0) return ACK_MODE_READBACK;
        if (signature.type == 0xF1 && signature.subType >= 0x01 && signature.subType <= 0x07) return ACK_MODE_STATE;
        if (signature.type == 0xF2 && signature.subType == 0x03) return ACK_MODE_TRIGGER;
        return ACK_MODE_NONE;
    }

    public boolean waitsForTerminalAck(String ackMode) {
        return ACK_MODE_STRICT.equalsIgnoreCase(ackMode) || ACK_MODE_PROGRESS.equalsIgnoreCase(ackMode);
    }

    /**
     * 是否允许设备上行与下行命令建立业务关联。
     *
     * <p>READBACK 不属于“必须等待的直接 ACK”，所以不会进入超时任务；但设备如果主动回传 C3/02，
     * 仍应按 commandId + F0 配置签名关联并收敛命令状态，避免调试台显示“未收到对应回复”。</p>
     */
    public boolean acceptsCorrelatedResponse(String ackMode) {
        return waitsForTerminalAck(ackMode) || ACK_MODE_READBACK.equalsIgnoreCase(ackMode);
    }

    public boolean matchesExpectedAck(SelfIotCommandDO command, UplinkEventContext context) {
        if (BleRemoteCommandAckSupport.isRemoteAction(command)) {
            return BleRemoteCommandAckSupport.matches(command, context);
        }
        ProtocolSignature expected = resolveExpectedSignature(command);
        if (expected == null || context == null || context.getLogType() == null || context.getLogSubType() == null) {
            return false;
        }
        int type = context.getLogType();
        int subType = context.getLogSubType();

        if (expected.type == 0xF2 && expected.subType == 0x10) {
            return type == 0xC2 && subType == 0x01 && matchesEcho(expected, context);
        }
        if (expected.type == 0xF2 && expected.subType == 0x11) {
            return type == 0xC2 && subType == 0x02 && matchesEcho(expected, context);
        }
        if (expected.type == 0xF1 && expected.subType == 0x0A) {
            return type == 0xC2 && subType == 0x03 && matchesUtcEcho(expected, context);
        }
        if (expected.type == 0xF1 && expected.subType == 0x09) {
            return type == 0xC2 && subType >= 0x04 && subType <= 0x07 && matchesEcho(expected, context)
                    && matchesExactOtaVersionEcho(expected, context);
        }
        if (expected.type == 0xF2 && expected.subType == 0x01) {
            return type == 0xC3 && subType == 0x01;
        }
        if (expected.type == 0xF2 && expected.subType == 0x02) {
            return type == 0xC3 && subType == 0x02 && matchesRequestedConfig(expected, context);
        }
        if (expected.type == 0xF3 && expected.subType == 0x01) {
            return type == 0xC4 && subType == 0x01 && matchesLockMac(expected, context);
        }
        if (expected.type == 0xF0 && expected.subType == 0x05) {
            // F0/05 content = 搜索槽位(1B) + 从机MAC(6B)。
            // C3/03 / C3/04 上行只携带从机MAC(+RSSI/FF)，不携带搜索槽位，
            // 所以终态只能按目标MAC关联；这也是前端禁止同批重复MAC的原因。
            return type == 0xC3 && (subType == 0x03 || subType == 0x04)
                    && matchesF005SearchMac(expected, context);
        }
        if (expected.type == 0xF0 && expected.subType == 0x04) {
            // C3/02 是“网关已接受并回显F0/04配置”的过程证据。必须严格比对完整 7B value
            // (marker/slot + childMac)，允许参与同一命令关联，但绝不能把命令提前置为成功终态。
            if (type == 0xC3 && subType == 0x02) {
                return matchesDirectF0Readback(expected, context);
            }

            if ("unbind_child".equals(command.getAction())) {
                // 当前解绑协议：下行 F0/04 + 00 + 真实门锁MAC；设备侧以 C5/02 作为解绑终态。
                // 解绑关联以 childMac 为主键，不再依赖“原slot + FFFFFFFFFFFF”清槽回读。
                return type == 0xC5 && subType == 0x02
                        && matchesF004Unbind(command, expected, context);
            }

            // bind_child：C3/05=搜索到目标广播(过程)，C3/06=未搜索到(失败终态)，
            // C5/01=BLE直连成功(成功终态)。childMac + slot 都必须匹配，避免一网关多锁串ACK。
            return ((type == 0xC3 && (subType == 0x05 || subType == 0x06))
                    || (type == 0xC5 && subType == 0x01))
                    && matchesF004ChildMacAndSlot(expected, context);
        }
        if (expected.type == 0xF0) {
            return type == 0xC3 && subType == 0x02 && matchesDirectF0Readback(expected, context);
        }
        return false;
    }

    public boolean isProgressEvent(SelfIotCommandDO command, UplinkEventContext context) {
        if (context == null) return false;
        // F0/04 的 C3/02 是配置接受/回显阶段，只推进过程状态，不结束命令。
        if (command != null
                && Integer.valueOf(0xC3).equals(context.getLogType())
                && Integer.valueOf(0x02).equals(context.getLogSubType())) {
            ProtocolSignature expected = resolveExpectedSignature(command);
            if (expected != null && expected.type == 0xF0 && expected.subType == 0x04
                    && matchesDirectF0Readback(expected, context)) {
                return true;
            }
        }
        return isProgressEvent(context);
    }

    public boolean isProgressEvent(UplinkEventContext context) {
        if (context == null) return false;
        // 协议 PDF：C2/04=升级成功(终态)，C2/05=准备升级(过程)。
        if (Integer.valueOf(0xC2).equals(context.getLogType())
                && Integer.valueOf(0x05).equals(context.getLogSubType())) return true;
        return Integer.valueOf(0xC3).equals(context.getLogType())
                && Integer.valueOf(0x05).equals(context.getLogSubType());
    }

    public boolean isFailureEvent(UplinkEventContext context) {
        if (context == null) return false;
        if (Integer.valueOf(0xC2).equals(context.getLogType())
                && Integer.valueOf(0x07).equals(context.getLogSubType())) return true;
        return Integer.valueOf(0xC3).equals(context.getLogType())
                && (Integer.valueOf(0x06).equals(context.getLogSubType())
                || Integer.valueOf(0x04).equals(context.getLogSubType()));
    }

    /**
     * F1/0A 不能只凭 C2/03 类型就判定成功。设备回执 content 必须与本次下发的
     * 4B 中国时间固件编码（真实 UTC 秒+28800）完全一致；否则旧回包可能误判成功。
     */
    private boolean matchesUtcEcho(ProtocolSignature expected, UplinkEventContext context) {
        if (expected.content == null || expected.content.length != 4 || context == null) return false;

        // 本协议0x51帧头已经统一为北京时间编码；直接比较原始wireSeconds。
        // 仍必须同时校验C2/03业务content 4B完全等于本次下发。
        long expectedWireSeconds = unsignedInt32(expected.content);
        Long reportWire = context.getWireSeconds();
        if (reportWire == null || !GatewayChinaTimeSync.matchesEchoHeaderTime(expectedWireSeconds, reportWire, 5L))
            return false;

        // C2/03 content 是本次F1/0A的业务回显，必须逐字节与TX中国时间编码完全一致。
        String actualHex = firstText(
                context.getContentHex(),
                context.getPayload() == null ? null : context.getPayload().get("contentHex"));
        if (StrUtil.isBlank(actualHex) || !LklHexUtils.isHex(actualHex)) return false;
        byte[] actual = LklHexUtils.fromHex(actualHex);
        return actual.length == 4 && Arrays.equals(expected.content, actual);
    }

    private long unsignedInt32(byte[] content) {
        if (content == null || content.length < 4) return 0L;
        return ((long) content[0] & 0xFFL) << 24
                | ((long) content[1] & 0xFFL) << 16
                | ((long) content[2] & 0xFFL) << 8
                | ((long) content[3] & 0xFFL);
    }

    private boolean matchesEcho(ProtocolSignature expected, UplinkEventContext context) {
        Map<String, Object> payload = context.getPayload();
        Integer echoType = oneByte(payload == null ? null : payload.get("echoCmdType"));
        Integer echoSubType = oneByte(payload == null ? null : payload.get("echoCmdSubType"));
        return echoType != null && echoSubType != null && echoType == expected.type && echoSubType == expected.subType;
    }

    /** OTA 回执必须回显同一版本，防止同一命令 ID 被旧固件/错包误判成功。 */
    private boolean matchesExactOtaVersionEcho(ProtocolSignature expected, UplinkEventContext context) {
        if (expected.content == null || expected.content.length != 1 || context.getPayload() == null) return false;
        Object echoLength = context.getPayload().get("echoContentLength");
        Object echoContent = context.getPayload().get("echoContentHex");
        if (!(echoLength instanceof Number) || ((Number) echoLength).intValue() != 1 || echoContent == null) return false;
        String hex = String.valueOf(echoContent).trim();
        return hex.matches("(?i)[0-9a-f]{2}") && hex.equalsIgnoreCase(LklHexUtils.toHex(expected.content));
    }

    @SuppressWarnings("unchecked")
    private boolean matchesRequestedConfig(ProtocolSignature expected, UplinkEventContext context) {
        if (expected.content == null || expected.content.length < 2) return false;
        int requestedType = expected.content[0] & 0xFF;
        int requestedSubType = expected.content[1] & 0xFF;
        Map<String, Object> payload = context.getPayload();
        Object value = payload == null ? null : payload.get("configuration");
        if (!(value instanceof Map)) return false;
        Map<String, Object> config = (Map<String, Object>) value;
        Integer actualType = oneByte(config.get("configType"));
        Integer actualSubType = oneByte(config.get("configSubType"));
        return actualType != null && actualSubType != null
                && actualType == requestedType && actualSubType == requestedSubType;
    }


    @SuppressWarnings("unchecked")
    private boolean matchesDirectF0Readback(ProtocolSignature expected, UplinkEventContext context) {
        Map<String, Object> payload = context.getPayload();
        Object value = payload == null ? null : payload.get("configuration");
        if (!(value instanceof Map)) return false;
        Map<String, Object> config = (Map<String, Object>) value;

        Integer actualType = oneByte(config.get("configType"));
        Integer actualSubType = oneByte(config.get("configSubType"));
        if (actualType == null || actualSubType == null
                || actualType != expected.type || actualSubType != expected.subType) {
            return false;
        }

        // F0/02 WiFi密码、F0/09密钥不会保留 valueHex，只能校验 F0 类型/子类型；
        // 非敏感配置（例如 F0/01 WiFi名称）必须继续校验真实回读值，不能把任何占位文本当通配符。
        Object actualValue = config.get("valueHex");
        boolean sensitive = Boolean.TRUE.equals(config.get("sensitive"));
        if (actualValue == null) return sensitive;
        String actualValueHex = String.valueOf(actualValue).trim();
        if (!LklHexUtils.isHex(actualValueHex)) return false;
        return LklHexUtils.toHex(expected.content).equalsIgnoreCase(LklHexUtils.toHex(LklHexUtils.fromHex(actualValueHex)));
    }

    private boolean matchesF005SearchMac(ProtocolSignature expected, UplinkEventContext context) {
        if (expected.content == null || expected.content.length != 7) return false;
        int slot = expected.content[0] & 0xFF;
        if (slot < LklGatewayBleProtocol.MIN_F005_SEARCH_SLOT
                || slot > LklGatewayBleProtocol.MAX_F005_SEARCH_SLOT) return false;
        String expectedMac = LklHexUtils.toHex(Arrays.copyOfRange(expected.content, 1, 7));
        Map<String, Object> payload = context.getPayload();
        String actualMac = payload == null || payload.get("deviceMac") == null
                ? null : normalizeMac(String.valueOf(payload.get("deviceMac")));
        return expectedMac.equals(actualMac);
    }

    private boolean matchesF004ChildMacAndSlot(ProtocolSignature expected, UplinkEventContext context) {
        // F0/04 content = slot(1B) + childMac(6B)
        if (expected.content == null || expected.content.length < 7) return false;
        String expectedMac = LklHexUtils.toHex(Arrays.copyOfRange(expected.content, 1, 7));
        Map<String, Object> payload = context.getPayload();
        String actualMac = payload == null || payload.get("childMac") == null
                ? null : normalizeMac(String.valueOf(payload.get("childMac")));
        Integer actualSlot = integerValue(payload == null ? null : payload.get("slotIndex"));
        int expectedSlot = expected.content[0] & 0xFF;
        return expectedMac.equals(actualMac)
                && actualSlot != null
                && actualSlot == expectedSlot;
    }

    private boolean matchesF004Unbind(SelfIotCommandDO command,
                                       ProtocolSignature expected,
                                       UplinkEventContext context) {
        if (expected.content == null || expected.content.length < 7 || command == null || context == null) return false;
        // 新协议下行必须是 00 + 真实门锁MAC。先校验命令本身，防止历史“slot + FF6”命令误吃新回执。
        if ((expected.content[0] & 0xFF) != LklGatewayBleProtocol.F004_UNBIND_MARKER) return false;
        String expectedMac = LklHexUtils.toHex(Arrays.copyOfRange(expected.content, 1, 7));
        String realChildMac = normalizeMac(command.getDeviceMac());
        if (realChildMac == null || !realChildMac.equals(expectedMac)) return false;

        Map<String, Object> payload = context.getPayload();
        String actualMac = payload == null || payload.get("childMac") == null
                ? null : normalizeMac(String.valueOf(payload.get("childMac")));
        // C5/02 上报仍携带“F004 + 原槽位 + 门锁MAC + 00”，但解绑定位以真实MAC为准；
        // 原槽位只用于日志/拓扑诊断，不作为解绑请求或ACK匹配的必要条件。
        return realChildMac.equals(actualMac);
    }

    private boolean matchesLockMac(ProtocolSignature expected, UplinkEventContext context) {
        if (expected.content == null || expected.content.length < 6) return false;
        String expectedMac = LklHexUtils.toHex(Arrays.copyOfRange(expected.content, 0, 6));
        Map<String, Object> payload = context.getPayload();
        String actualMac = payload == null || payload.get("lockMac") == null ? null : normalizeMac(String.valueOf(payload.get("lockMac")));
        return expectedMac.equals(actualMac);
    }

    @SuppressWarnings("unchecked")
    public ProtocolSignature resolveExpectedSignature(SelfIotCommandDO command) {
        if (command == null) return null;
        Map<String, Object> payload = Collections.emptyMap();
        if (StrUtil.isNotBlank(command.getPayloadJson())) {
            try {
                Map<String, Object> parsed = JsonUtils.parseObject(command.getPayloadJson(), Map.class);
                if (parsed != null) payload = parsed;
            } catch (Exception ignored) {
                // fail-closed，继续按 action 推导。
            }
        }
        String frameHex = firstText(payload.get("frameHex"), payload.get("payloadHex"));
        if (StrUtil.isNotBlank(frameHex)) {
            try {
                LklGatewayMqttFrame frame = LklGatewayMqttFrameCodec.parseDownlink(LklHexUtils.fromHex(frameHex));
                return new ProtocolSignature(frame.getCommandType(), frame.getCommandSubType(), frame.getContent());
            } catch (Exception ignored) {
                return null;
            }
        }
        Integer type = oneByte(firstText(payload.get("cmdTypeHex"), payload.get("cmdType")));
        Integer subType = oneByte(firstText(payload.get("cmdSubTypeHex"), payload.get("cmdSubType")));
        if (type != null && subType != null) {
            String contentHex = firstText(payload.get("contentHex"), payload.get("content"));
            String contentText = firstText(payload.get("contentText"));
            byte[] content = StrUtil.isNotBlank(contentHex) ? LklHexUtils.fromHex(contentHex)
                    : contentText == null ? new byte[0] : contentText.getBytes(StandardCharsets.UTF_8);
            return new ProtocolSignature(type, subType, content);
        }
        try {
            byte[] frame = LklGatewayBleProtocol.buildDefaultDownlink(
                    normalizeMac(command.getGatewayMac()),
                    command.getProtocolCommandId() == null ? 0L : command.getProtocolCommandId(),
                    normalizeMac(command.getDeviceMac()),
                    command.getAction(), payload);
            LklGatewayMqttFrame parsed = LklGatewayMqttFrameCodec.parseDownlink(frame);
            return new ProtocolSignature(parsed.getCommandType(), parsed.getCommandSubType(), parsed.getContent());
        } catch (Exception ignored) {
            return null;
        }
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

    private Integer integerValue(Object value) {
        if (value == null) return null;
        if (value instanceof Number) return ((Number) value).intValue();
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (Exception ignored) {
            return null;
        }
    }

    private String firstText(Object... values) {
        if (values == null) return null;
        for (Object value : values) {
            if (value != null && StrUtil.isNotBlank(String.valueOf(value))) return String.valueOf(value).trim();
        }
        return null;
    }

    private String normalizeMac(String mac) {
        return mac == null ? null : mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }

    public static class ProtocolSignature {
        private final int type;
        private final int subType;
        private final byte[] content;

        private ProtocolSignature(int type, int subType, byte[] content) {
            this.type = type;
            this.subType = subType;
            this.content = content == null ? new byte[0] : Arrays.copyOf(content, content.length);
        }

        public int getType() { return type; }
        public int getSubType() { return subType; }
        public byte[] getContent() { return Arrays.copyOf(content, content.length); }

        @Override
        public String toString() {
            return String.format("%02X/%02X", type, subType);
        }
    }
}
