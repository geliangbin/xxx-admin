package com.nexloko.lkl.module.hotel.service.iot.command;

import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import com.nexloko.lkl.module.hotel.service.iot.remote.BleLockReplyCodec;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 远程开锁真实设备回执匹配：C4/01 上行 logId 是设备独立流水号，绝不当作下行 commandId。
 * 只有经过 MAC、B0 命令(A0/A4)、3B BLE 序列、时间窗四重验证的回包才能结单。
 * B1 不属于命令 ACK，绝不能用 B1 的 01 结果代替 B0。
 */
public final class BleRemoteCommandAckSupport {
    private BleRemoteCommandAckSupport() {}

    public static boolean isRemoteAction(SelfIotCommandDO command) {
        if (command == null) return false;
        String action = command.getAction();
        return "remote_unlock_sync_clock".equals(action)
                || "remote_normal_unlock".equals(action)
                || "remote_emergency_unlock".equals(action);
    }

    public static int expectedInstruction(SelfIotCommandDO command) {
        return command != null && "remote_unlock_sync_clock".equals(command.getAction()) ? 0xA0 : 0xA4;
    }

    /** 只识别完整的 C4/01 B0(19B)；其它 BLE 消息不进入此匹配路径。 */
    public static BleLockReplyCodec.B0 extractB0(UplinkEventContext context) {
        if (context == null || !Integer.valueOf(0xC4).equals(context.getLogType())
                || !Integer.valueOf(0x01).equals(context.getLogSubType())) return null;
        String hex = context.getContentHex();
        if (hex == null || hex.length() != 50 || !hex.matches("(?i)[0-9a-f]{50}")
                || !"B0".equalsIgnoreCase(hex.substring(12, 14))) return null;
        BleLockReplyCodec.B0 b0 = BleLockReplyCodec.decodeB0(hex, hex.substring(0, 12));
        if (b0 == null || (b0.getInstruction() != 0xA0 && b0.getInstruction() != 0xA4)) return null;
        return b0;
    }

    @SuppressWarnings("unchecked")
    public static boolean matches(SelfIotCommandDO command, UplinkEventContext context) {
        if (!isRemoteAction(command) || context == null || command.getDeviceMac() == null
                || command.getGatewayMac() == null || context.getGatewayMac() == null
                || !command.getGatewayMac().equalsIgnoreCase(context.getGatewayMac())
                || !Boolean.TRUE.equals(context.getTopicGatewayMacMatched())) return false;
        BleLockReplyCodec.B0 b0 = extractB0(context);
        if (b0 == null || b0.getInstruction() != expectedInstruction(command)) return false;
        // 包头 MAC 和 B0 内嵌 MAC 都必须等于命令目标门锁。
        if (BleLockReplyCodec.decodeB0(context.getContentHex(), command.getDeviceMac()) == null) return false;
        if (command.getCreateTime() == null || context.getReportTime() == null) return false;
        LocalDateTime received = context.getReportTime();
        if (received.isBefore(command.getCreateTime().minusSeconds(1))) return false;
        if (command.getExpireTime() != null && received.isAfter(command.getExpireTime().plusSeconds(10))) return false;
        try {
            Map<String, Object> payload = JsonUtils.parseObject(command.getPayloadJson(), Map.class);
            if (payload == null || !(payload.get("businessMetadata") instanceof Map)) return false;
            Map<?, ?> metadata = (Map<?, ?>) payload.get("businessMetadata");
            Object seqValue = metadata.get("bleSequence");
            if (seqValue == null) return false;
            long sequence = Long.parseLong(String.valueOf(seqValue));
            if (sequence < 0 || sequence > 0xFFFFFF || sequence != b0.getSequence()) return false;
            // 同时核对落库原始下行帧中的 MAC + A0/A4 + 序列号，防止元数据损坏或
            // 不同用途 F3/01 命令被误用作远程开锁关联候选。
            Object wireValue = payload.get("contentHex");
            if (!(wireValue instanceof String)) return false;
            String wire = ((String) wireValue).trim();
            int expectedLength = expectedInstruction(command) == 0xA0 ? 36 : 52;
            if (wire.length() != expectedLength || !wire.matches("(?i)[0-9a-f]+")
                    || !wire.substring(0, 12).equalsIgnoreCase(command.getDeviceMac())
                    || Integer.parseInt(wire.substring(12, 14), 16) != expectedInstruction(command)) return false;
            return Long.parseLong(wire.substring(14, 20), 16) == sequence;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    public static String resultCode(BleLockReplyCodec.B0 b0) {
        if (b0 == null) return "BLE_B0_INVALID";
        return String.format(java.util.Locale.ROOT, "BLE_%02X_%02X", b0.getInstruction(), b0.getResultCode());
    }

    public static String resultMessage(BleLockReplyCodec.B0 b0) {
        if (b0 == null) return "无效BLE回执";
        String action = b0.getInstruction() == 0xA0 ? "A0对时" : "A4远程开锁";
        return b0.getResultCode() == 1
                ? (b0.getInstruction() == 0xA0 ? "门锁B0确认A0对时成功"
                    : "门锁B0确认A4开锁指令执行成功；物理开门需独立确认")
                : "门锁B0拒绝" + action + "，设备结果码="
                    + String.format(java.util.Locale.ROOT, "%02X", b0.getResultCode());
    }
}
